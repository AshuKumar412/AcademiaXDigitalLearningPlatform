package soa.enrollmentservice;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import soa.enrollmentservice.client.CourseClient;
import soa.enrollmentservice.client.PaymentClient;
import soa.enrollmentservice.client.UserClient;
import soa.enrollmentservice.dto.CourseClientResponse;
import soa.enrollmentservice.dto.EnrollmentRequest;
import soa.enrollmentservice.dto.EnrollmentResponse;
import soa.enrollmentservice.dto.WaitlistResponse;
import soa.enrollmentservice.model.Enrollment;
import soa.enrollmentservice.model.WaitlistEntry;
import soa.enrollmentservice.repository.EnrollmentRepository;
import soa.enrollmentservice.service.EnrollmentService;
import soa.enrollmentservice.service.NotificationService;
import soa.enrollmentservice.service.WaitlistService;

class EnrollmentSelfEnrollmentTest {

    private EnrollmentRepository enrollmentRepository;
    private CourseClient courseClient;
    private PaymentClient paymentClient;
    private UserClient userClient;
    private NotificationService notificationService;
    private WaitlistService waitlistService;
    private EnrollmentService enrollmentService;

    @BeforeEach
    void setUp() {
        enrollmentRepository = mock(EnrollmentRepository.class);
        courseClient = mock(CourseClient.class);
        paymentClient = mock(PaymentClient.class);
        userClient = mock(UserClient.class);
        notificationService = mock(NotificationService.class);
        waitlistService = mock(WaitlistService.class);
        enrollmentService = new EnrollmentService(
                enrollmentRepository, courseClient, paymentClient, userClient, notificationService, waitlistService);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(String username, String role) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        username, null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    @Test
    void testSelfEnroll_OkWithoutStudentIdInPayload() {
        authenticateAs("student_alice", "STUDENT");
        EnrollmentRequest req = new EnrollmentRequest();
        req.setCourseId(10L);
        req.setAutoPay(false);

        CourseClientResponse course = new CourseClientResponse();
        course.setId(10L);
        course.setTitle("Algorithms");
        course.setPrice(new BigDecimal("1500.00"));
        when(courseClient.getCourseById(10L)).thenReturn(course);
        when(courseClient.reserveSeat(10L)).thenReturn(ResponseEntity.ok(true));
        when(enrollmentRepository.findByStudentIdAndCourseId("student_alice", 10L)).thenReturn(Optional.empty());
        when(enrollmentRepository.save(any(Enrollment.class))).thenAnswer(inv -> {
            Enrollment e = inv.getArgument(0);
            e.setId(501L);
            return e;
        });

        EnrollmentResponse resp = enrollmentService.createEnrollment(req);
        assertEquals("student_alice", resp.getStudentId());
        assertEquals("PENDING_PAYMENT", resp.getStatus());
    }

    @Test
    void testEnrollAsAnotherStudent_ThrowsAccessDenied() {
        authenticateAs("student_alice", "STUDENT");
        EnrollmentRequest req = new EnrollmentRequest();
        req.setStudentId("student_bob");
        req.setCourseId(10L);

        when(userClient.getUserById("student_alice")).thenReturn(ResponseEntity.ok(null));

        assertThrows(AccessDeniedException.class, () -> enrollmentService.createEnrollment(req));
        verify(enrollmentRepository, never()).save(any());
    }

    @Test
    void testAutoPay_BlockedForPaidCourseAsStudent() {
        authenticateAs("student_alice", "STUDENT");
        EnrollmentRequest req = new EnrollmentRequest();
        req.setCourseId(10L);
        req.setAutoPay(true);

        CourseClientResponse paidCourse = new CourseClientResponse();
        paidCourse.setId(10L);
        paidCourse.setTitle("Paid Course");
        paidCourse.setPrice(new BigDecimal("999.00"));
        when(courseClient.getCourseById(10L)).thenReturn(paidCourse);
        when(courseClient.reserveSeat(10L)).thenReturn(ResponseEntity.ok(true));
        when(enrollmentRepository.findByStudentIdAndCourseId("student_alice", 10L)).thenReturn(Optional.empty());
        when(enrollmentRepository.save(any(Enrollment.class))).thenAnswer(inv -> {
            Enrollment e = inv.getArgument(0);
            e.setId(502L);
            return e;
        });

        assertThrows(IllegalArgumentException.class, () -> enrollmentService.createEnrollment(req));
        verify(paymentClient, never()).createPayment(any());
        verify(courseClient).releaseSeat(10L);
    }

    @Test
    void testCourseFull_AddsStudentToWaitlist() {
        authenticateAs("student_alice", "STUDENT");
        EnrollmentRequest req = new EnrollmentRequest();
        req.setCourseId(20L);

        CourseClientResponse fullCourse = new CourseClientResponse();
        fullCourse.setId(20L);
        fullCourse.setTitle("Full Course");
        fullCourse.setPrice(new BigDecimal("500.00"));
        when(courseClient.getCourseById(20L)).thenReturn(fullCourse);
        when(enrollmentRepository.findByStudentIdAndCourseId("student_alice", 20L)).thenReturn(Optional.empty());
        when(courseClient.reserveSeat(20L)).thenThrow(new IllegalStateException("Course capacity reached"));

        WaitlistResponse wl = new WaitlistResponse();
        wl.setCourseId(20L);
        wl.setStudentId("student_alice");
        wl.setPosition(1);
        wl.setStatus("WAITING");
        when(waitlistService.addToWaitlist(20L, "student_alice")).thenReturn(wl);

        EnrollmentResponse resp = enrollmentService.createEnrollment(req);
        assertEquals("WAITLISTED", resp.getStatus());
        assertEquals("student_alice", resp.getStudentId());
        assertTrue(resp.getFailureReason().contains("#1"));
    }

    @Test
    void testCancelEnrollment_PromotesNextWaitlistedStudent() {
        authenticateAs("student_alice", "STUDENT");
        Enrollment enrollment = new Enrollment();
        enrollment.setId(300L);
        enrollment.setStudentId("student_alice");
        enrollment.setCourseId(20L);
        enrollment.setStatus("PENDING_PAYMENT");
        enrollment.setSeatReserved(true);

        when(enrollmentRepository.findById(300L)).thenReturn(Optional.of(enrollment));
        when(enrollmentRepository.save(any(Enrollment.class))).thenAnswer(inv -> inv.getArgument(0));

        WaitlistEntry promoted = new WaitlistEntry();
        promoted.setId(90L);
        promoted.setCourseId(20L);
        promoted.setStudentId("student_bob");
        promoted.setStatus("PROMOTED");
        when(waitlistService.promoteNextInWaitlist(20L)).thenReturn(promoted);

        EnrollmentResponse resp = enrollmentService.cancelEnrollment(300L, "User cancelled");
        assertEquals("CANCELLED", resp.getStatus());
        verify(courseClient).releaseSeat(20L);
        verify(waitlistService).promoteNextInWaitlist(20L);
    }
}
