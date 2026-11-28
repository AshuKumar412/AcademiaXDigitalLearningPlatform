package soa.courseservice;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import soa.courseservice.client.EnrollmentClient;
import soa.courseservice.client.PaymentClient;
import soa.courseservice.client.UserClient;
import soa.courseservice.dto.InstructorAnalyticsResponse;
import soa.courseservice.model.Course;
import soa.courseservice.repository.CourseRepository;
import soa.courseservice.service.CourseService;

class InstructorAnalyticsTest {

    private CourseRepository courseRepository;
    private PaymentClient paymentClient;
    private CourseService courseService;

    @BeforeEach
    void setUp() {
        courseRepository = mock(CourseRepository.class);
        UserClient userClient = mock(UserClient.class);
        EnrollmentClient enrollmentClient = mock(EnrollmentClient.class);
        paymentClient = mock(PaymentClient.class);
        courseService = new CourseService(courseRepository, userClient, enrollmentClient, paymentClient);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(String username, String role) {
        var auth = new UsernamePasswordAuthenticationToken(
                username, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    void testGetInstructorAnalytics_StudentBlocked() {
        authenticateAs("student1", "STUDENT");
        assertThrows(AccessDeniedException.class, () -> courseService.getInstructorAnalytics(null));
    }

    @Test
    void testGetInstructorAnalytics_InstructorSeesOwnCoursesAndRevenue() {
        authenticateAs("inst1", "INSTRUCTOR");

        Course c1 = new Course();
        c1.setId(10L);
        c1.setTitle("Java Microservices");
        c1.setInstructorId("inst1");
        c1.setApprovalStatus("PUBLISHED");
        c1.setEnrolledCount(15);
        c1.setCapacity(30);
        c1.setAverageRating(4.5);
        c1.setReviewCount(4);

        Course c2 = new Course();
        c2.setId(11L);
        c2.setTitle("Spring Security Draft");
        c2.setInstructorId("inst1");
        c2.setApprovalStatus("DRAFT");
        c2.setEnrolledCount(0);
        c2.setCapacity(20);
        c2.setAverageRating(0.0);
        c2.setReviewCount(0);

        when(courseRepository.findByInstructorId("inst1")).thenReturn(List.of(c1, c2));
        when(paymentClient.getRevenueByCourses(List.of(10L, 11L))).thenReturn(Map.of(
                "totalRevenue", new BigDecimal("17700.00"),
                "verifiedPurchases", 15,
                "revenueByCourse", Map.of("10", new BigDecimal("17700.00"))
        ));

        // Even if instructor passes another instructorId, it must be ignored and forced to inst1
        InstructorAnalyticsResponse res = courseService.getInstructorAnalytics("inst2");

        assertEquals("inst1", res.getInstructorId());
        assertEquals(2, res.getTotalCourses());
        assertEquals(1, res.getPublishedCourses());
        assertEquals(15, res.getTotalEnrolledStudents());
        assertEquals(50, res.getTotalCapacity());
        assertEquals(new BigDecimal("17700.00"), res.getTotalRevenue());
        assertEquals(15, res.getVerifiedPurchases());
        assertEquals(4.5, res.getAverageRating());
        assertEquals(4, res.getTotalReviews());
        assertEquals(2, res.getCourses().size());
        assertEquals(new BigDecimal("17700.00"), res.getCourses().get(0).getRevenue());
    }
}
