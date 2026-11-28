package soa.courseservice.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import soa.courseservice.client.EnrollmentClient;
import soa.courseservice.dto.ReviewRequest;
import soa.courseservice.dto.ReviewResponse;
import soa.courseservice.exception.CourseNotFoundException;
import soa.courseservice.model.Course;
import soa.courseservice.model.CourseReview;
import soa.courseservice.repository.CourseRepository;
import soa.courseservice.repository.CourseReviewRepository;

@Service
public class ReviewService {

    private final CourseRepository courseRepository;
    private final CourseReviewRepository reviewRepository;
    private final EnrollmentClient enrollmentClient;

    public ReviewService(CourseRepository courseRepository, CourseReviewRepository reviewRepository) {
        this(courseRepository, reviewRepository, null);
    }

    @Autowired
    public ReviewService(CourseRepository courseRepository,
                         CourseReviewRepository reviewRepository,
                         EnrollmentClient enrollmentClient) {
        this.courseRepository = courseRepository;
        this.reviewRepository = reviewRepository;
        this.enrollmentClient = enrollmentClient;
    }

    /**
     * Submits a rating (1-5) and optional comment for a published course.
     * Only enrolled or completed students may submit one review per course.
     */
    @Transactional
    public ReviewResponse submitReview(Long courseId, ReviewRequest request) {
        if (request == null || request.getRating() == null || request.getRating() < 1 || request.getRating() > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5");
        }

        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new CourseNotFoundException("Course not found with id: " + courseId));

        if (!"PUBLISHED".equalsIgnoreCase(course.getApprovalStatus())) {
            throw new CourseNotFoundException("Course not found with id: " + courseId);
        }

        String studentId = getCurrentUser();
        if (studentId == null || studentId.isBlank()) {
            throw new AccessDeniedException("Authentication is required to submit a review");
        }

        boolean enrolled = false;
        if (enrollmentClient != null) {
            try {
                enrolled = Boolean.TRUE.equals(enrollmentClient.hasEnrolledAccess(courseId, studentId));
            } catch (Exception e) {
                throw new AccessDeniedException("Unable to verify enrollment for course " + courseId);
            }
        }
        if (!enrolled) {
            throw new AccessDeniedException("Only enrolled students can review this course");
        }

        if (reviewRepository.existsByCourseIdAndStudentId(courseId, studentId)) {
            throw new IllegalStateException("You have already submitted a review for this course");
        }

        CourseReview review = new CourseReview();
        review.setCourseId(courseId);
        review.setStudentId(studentId);
        review.setRating(request.getRating());
        review.setComment(request.getComment() != null ? request.getComment().trim() : null);

        CourseReview saved = reviewRepository.save(review);
        recalculateCourseRating(course);
        return toResponse(saved);
    }

    public List<ReviewResponse> getReviewsForCourse(Long courseId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new CourseNotFoundException("Course not found with id: " + courseId));

        if (!"PUBLISHED".equalsIgnoreCase(course.getApprovalStatus()) && !isCurrentUserAdmin()) {
            throw new CourseNotFoundException("Course not found with id: " + courseId);
        }

        return reviewRepository.findByCourseIdOrderByCreatedAtDesc(courseId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public void deleteReview(Long courseId, Long reviewId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new CourseNotFoundException("Course not found with id: " + courseId));

        CourseReview review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Review not found with id: " + reviewId));

        if (!courseId.equals(review.getCourseId())) {
            throw new IllegalArgumentException("Review does not belong to course " + courseId);
        }

        String currentUser = getCurrentUser();
        if (!isCurrentUserAdmin() && (currentUser == null || !currentUser.equalsIgnoreCase(review.getStudentId()))) {
            throw new AccessDeniedException("You can only delete your own review");
        }

        reviewRepository.delete(review);
        recalculateCourseRating(course);
    }

    private void recalculateCourseRating(Course course) {
        List<CourseReview> all = reviewRepository.findByCourseIdOrderByCreatedAtDesc(course.getId());
        int count = all.size();
        double avg = count == 0 ? 0.0 : Math.round(
                (all.stream().mapToInt(CourseReview::getRating).average().orElse(0.0)) * 100.0
        ) / 100.0;
        course.setReviewCount(count);
        course.setAverageRating(avg);
        courseRepository.save(course);
    }

    private ReviewResponse toResponse(CourseReview review) {
        ReviewResponse res = new ReviewResponse();
        res.setId(review.getId());
        res.setCourseId(review.getCourseId());
        res.setStudentId(review.getStudentId());
        res.setRating(review.getRating());
        res.setComment(review.getComment());
        res.setCreatedAt(review.getCreatedAt());
        return res;
    }

    private String getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return null;
    }

    private boolean isCurrentUserAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ADMIN"));
        }
        return false;
    }
}
