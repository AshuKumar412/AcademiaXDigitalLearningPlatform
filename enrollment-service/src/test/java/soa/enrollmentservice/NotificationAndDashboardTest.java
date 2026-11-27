package soa.enrollmentservice;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import soa.enrollmentservice.client.CourseClient;
import soa.enrollmentservice.client.PaymentClient;
import soa.enrollmentservice.client.UserClient;
import soa.enrollmentservice.dto.CourseClientResponse;
import soa.enrollmentservice.dto.StudentDashboardResponse;
import soa.enrollmentservice.model.Enrollment;
import soa.enrollmentservice.model.Notification;
import soa.enrollmentservice.repository.EnrollmentRepository;
import soa.enrollmentservice.repository.NotificationRepository;
import soa.enrollmentservice.service.EnrollmentService;
import soa.enrollmentservice.service.NotificationService;

class NotificationAndDashboardTest {

    private NotificationRepository notificationRepository;
    private NotificationService notificationService;
    private EnrollmentRepository enrollmentRepository;
    private CourseClient courseClient;
    private EnrollmentService enrollmentService;

    @BeforeEach
    void setup() {
        notificationRepository = Mockito.mock(NotificationRepository.class);
        notificationService = new NotificationService(notificationRepository);
        enrollmentRepository = Mockito.mock(EnrollmentRepository.class);
        courseClient = Mockito.mock(CourseClient.class);
        PaymentClient paymentClient = Mockito.mock(PaymentClient.class);
        UserClient userClient = Mockito.mock(UserClient.class);
        enrollmentService = new EnrollmentService(
                enrollmentRepository, courseClient, paymentClient, userClient, notificationService);
        setAuth("student1", "STUDENT");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void setAuth(String username, String role) {
        var auth = new UsernamePasswordAuthenticationToken(
                username, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    void createNotification_deduplicatesByReferenceKey() {
        when(notificationRepository.existsByReferenceKey("ENR-1")).thenReturn(false).thenReturn(true);
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        Notification first = notificationService.createNotification("student1", "Title", "Msg", "ENROLLMENT", "ENR-1");
        Notification duplicate = notificationService.createNotification("student1", "Title", "Msg", "ENROLLMENT", "ENR-1");

        assertNotNull(first);
        assertNull(duplicate);
        verify(notificationRepository, times(1)).save(any(Notification.class));
    }

    @Test
    void markAsRead_preventsUnauthorizedUserAccess() {
        Notification n = new Notification();
        n.setId(5L);
        n.setUserId("other_student");
        n.setRead(false);
        when(notificationRepository.findById(5L)).thenReturn(Optional.of(n));

        assertThrows(AccessDeniedException.class, () -> notificationService.markAsRead(5L));
    }

    @Test
    void markAsRead_andMarkAllAsRead_andUnreadCount_workForOwner() {
        Notification n1 = new Notification();
        n1.setId(1L);
        n1.setUserId("student1");
        n1.setRead(false);

        when(notificationRepository.findById(1L)).thenReturn(Optional.of(n1));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));
        when(notificationRepository.countByUserIdInAndIsReadFalse(anyCollection())).thenReturn(2L);
        when(notificationRepository.findByUserIdInOrderByCreatedAtDesc(anyCollection())).thenReturn(List.of(n1));

        assertEquals(2L, notificationService.getUnreadCount());

        Notification read = notificationService.markAsRead(1L);
        assertTrue(read.isRead());

        n1.setRead(false);
        assertEquals(1, notificationService.markAllAsRead());
    }

    @Test
    void studentDashboard_aggregatesRealEnrollmentsWithoutFabricatingCompletion() {
        Enrollment e1 = new Enrollment();
        e1.setId(1L);
        e1.setStudentId("student1");
        e1.setCourseId(2L);
        e1.setStatus("ENROLLED");
        e1.setSeatReserved(true);
        e1.setCreatedAt(LocalDateTime.now());

        Enrollment e2 = new Enrollment();
        e2.setId(2L);
        e2.setStudentId("student1");
        e2.setCourseId(3L);
        e2.setStatus("PENDING_PAYMENT");
        e2.setSeatReserved(true);
        e2.setCreatedAt(LocalDateTime.now());

        when(enrollmentRepository.findByStudentId("student1")).thenReturn(List.of(e1, e2));

        CourseClientResponse c2 = new CourseClientResponse();
        c2.setId(2L);
        c2.setTitle("Distributed Systems");
        c2.setInstructor("Dr. Amit");
        when(courseClient.getCourseById(2L)).thenReturn(c2);
        // Simulate downstream failure for course 3
        when(courseClient.getCourseById(3L)).thenThrow(new RuntimeException("Course Service timeout"));

        StudentDashboardResponse dash = enrollmentService.getStudentDashboard();

        assertEquals("student1", dash.getStudentId());
        assertEquals(2, dash.getTotalEnrolledCourses());
        assertEquals(1, dash.getActiveEnrollments());
        assertEquals(0, dash.getCompletedCourses()); // Never assumes ENROLLED == COMPLETED
        assertEquals(1, dash.getPendingPayments());
        assertEquals("Distributed Systems", dash.getCourses().get(0).getCourseTitle());
        assertEquals("Course #3", dash.getCourses().get(1).getCourseTitle()); // Graceful fallback
    }

    @Test
    void studentDashboard_requiresAuthentication() {
        SecurityContextHolder.clearContext();
        assertThrows(AccessDeniedException.class, () -> enrollmentService.getStudentDashboard());
    }
}
