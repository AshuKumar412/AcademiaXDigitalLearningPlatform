package soa.courseservice;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import soa.courseservice.client.EnrollmentClient;
import soa.courseservice.dto.ReviewRequest;
import soa.courseservice.dto.ReviewResponse;
import soa.courseservice.model.Course;
import soa.courseservice.model.CourseReview;
import soa.courseservice.repository.CourseRepository;
import soa.courseservice.repository.CourseReviewRepository;
import soa.courseservice.service.ReviewService;

class ReviewServiceTest {

    private CourseRepository courseRepository;
    private CourseReviewRepository reviewRepository;
    private EnrollmentClient enrollmentClient;
    private ReviewService reviewService;

    @BeforeEach
    void setUp() {
        courseRepository = mock(CourseRepository.class);
        reviewRepository = mock(CourseReviewRepository.class);
        enrollmentClient = mock(EnrollmentClient.class);
        reviewService = new ReviewService(courseRepository, reviewRepository, enrollmentClient);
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

    private Course publishedCourse(Long id) {
        Course c = new Course();
        c.setId(id);
        c.setTitle("Test Course");
        c.setApprovalStatus("PUBLISHED");
        return c;
    }

    @Test
    void testSubmitReview_WithoutEnrollment_ThrowsAccessDenied() {
        authenticateAs("student1", "STUDENT");
        when(courseRepository.findById(1L)).thenReturn(Optional.of(publishedCourse(1L)));
        when(enrollmentClient.hasEnrolledAccess(1L, "student1")).thenReturn(false);

        ReviewRequest req = new ReviewRequest();
        req.setRating(5);
        req.setComment("Great course");

        assertThrows(AccessDeniedException.class, () -> reviewService.submitReview(1L, req));
    }

    @Test
    void testSubmitReview_InvalidRating_ThrowsBadRequest() {
        authenticateAs("student1", "STUDENT");
        ReviewRequest reqLow = new ReviewRequest();
        reqLow.setRating(0);
        assertThrows(IllegalArgumentException.class, () -> reviewService.submitReview(1L, reqLow));

        ReviewRequest reqHigh = new ReviewRequest();
        reqHigh.setRating(6);
        assertThrows(IllegalArgumentException.class, () -> reviewService.submitReview(1L, reqHigh));
    }

    @Test
    void testSubmitReview_EnrolledStudent_CalculatesAverageAndSaves() {
        authenticateAs("student1", "STUDENT");
        Course course = publishedCourse(1L);
        when(courseRepository.findById(1L)).thenReturn(Optional.of(course));
        when(enrollmentClient.hasEnrolledAccess(1L, "student1")).thenReturn(true);
        when(reviewRepository.existsByCourseIdAndStudentId(1L, "student1")).thenReturn(false);

        CourseReview saved = new CourseReview();
        saved.setId(10L);
        saved.setCourseId(1L);
        saved.setStudentId("student1");
        saved.setRating(5);
        saved.setComment("Excellent!");
        when(reviewRepository.save(any(CourseReview.class))).thenReturn(saved);

        CourseReview existingOther = new CourseReview();
        existingOther.setRating(4);
        when(reviewRepository.findByCourseIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(saved, existingOther));

        ReviewRequest req = new ReviewRequest();
        req.setRating(5);
        req.setComment("Excellent!");

        ReviewResponse res = reviewService.submitReview(1L, req);

        assertEquals(5, res.getRating());
        assertEquals("student1", res.getStudentId());
        assertEquals(2, course.getReviewCount());
        assertEquals(4.5, course.getAverageRating());
        verify(courseRepository).save(course);
    }

    @Test
    void testSubmitReview_DuplicateReview_ThrowsConflict() {
        authenticateAs("student1", "STUDENT");
        when(courseRepository.findById(1L)).thenReturn(Optional.of(publishedCourse(1L)));
        when(enrollmentClient.hasEnrolledAccess(1L, "student1")).thenReturn(true);
        when(reviewRepository.existsByCourseIdAndStudentId(1L, "student1")).thenReturn(true);

        ReviewRequest req = new ReviewRequest();
        req.setRating(4);

        assertThrows(IllegalStateException.class, () -> reviewService.submitReview(1L, req));
    }

    @Test
    void testDeleteReview_UpdatesAverageRating() {
        authenticateAs("student1", "STUDENT");
        Course course = publishedCourse(1L);
        course.setReviewCount(1);
        course.setAverageRating(5.0);

        CourseReview review = new CourseReview();
        review.setId(10L);
        review.setCourseId(1L);
        review.setStudentId("student1");
        review.setRating(5);

        when(courseRepository.findById(1L)).thenReturn(Optional.of(course));
        when(reviewRepository.findById(10L)).thenReturn(Optional.of(review));
        when(reviewRepository.findByCourseIdOrderByCreatedAtDesc(1L)).thenReturn(List.of());

        reviewService.deleteReview(1L, 10L);

        verify(reviewRepository).delete(review);
        assertEquals(0, course.getReviewCount());
        assertEquals(0.0, course.getAverageRating());
    }
}
