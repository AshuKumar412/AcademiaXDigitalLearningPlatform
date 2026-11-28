package soa.courseservice.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import soa.courseservice.dto.CourseContentResponse;
import soa.courseservice.dto.CourseRequest;
import soa.courseservice.dto.CourseResponse;
import soa.courseservice.dto.CourseSearchResponse;
import soa.courseservice.dto.InstructorAnalyticsResponse;
import soa.courseservice.dto.ReviewRequest;
import soa.courseservice.dto.ReviewResponse;
import soa.courseservice.service.CourseService;
import soa.courseservice.service.ReviewService;

@RestController
@RequestMapping("/courses")
public class CourseController {

    private final CourseService courseService;
    private final ReviewService reviewService;

    public CourseController(CourseService courseService, ReviewService reviewService) {
        this.courseService = courseService;
        this.reviewService = reviewService;
    }

    // CREATE
    @PostMapping
    public CourseResponse createCourse(@RequestBody CourseRequest request) {
        return courseService.createCourse(request);
    }

    // READ ALL
    @GetMapping
    public List<CourseResponse> getAllCourses() {
        return courseService.getAllCourses();
    }

    // SMART SEARCH & FILTER
    @GetMapping("/search")
    public CourseSearchResponse searchCourses(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String instructor,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "false") boolean availableOnly,
            @RequestParam(defaultValue = "title") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return courseService.searchCourses(q, instructor, category, availableOnly, sortBy, sortDir, page, size);
    }

    // DISTINCT CATEGORIES
    @GetMapping("/categories")
    public List<String> getCategories() {
        return courseService.getCategories();
    }

    // PENDING APPROVAL QUEUE (ADMIN)
    @GetMapping("/pending-approval")
    public List<CourseResponse> getPendingApprovalCourses() {
        return courseService.getPendingApprovalCourses();
    }

    // ZERO-PRICE MIGRATION AUDIT REPORT (ADMIN)
    @GetMapping("/admin/zero-price-report")
    public List<CourseResponse> getZeroPriceAuditReport() {
        return courseService.getZeroPriceAuditReport();
    }

    // SUBMIT FOR REVIEW (INSTRUCTOR / ADMIN)
    @PostMapping("/{id}/submit")
    public CourseResponse submitForReview(@PathVariable Long id) {
        return courseService.submitForReview(id);
    }

    // APPROVE & PUBLISH (ADMIN)
    @PostMapping("/{id}/approve")
    public CourseResponse approveCourse(@PathVariable Long id) {
        return courseService.approveCourse(id);
    }

    // REJECT COURSE (ADMIN)
    @PostMapping("/{id}/reject")
    public CourseResponse rejectCourse(
            @PathVariable Long id,
            @RequestBody(required = false) java.util.Map<String, String> body) {
        String reason = body != null ? body.get("reason") : null;
        return courseService.rejectCourse(id, reason);
    }

    // READ BY ID
    @GetMapping("/{id}")
    public CourseResponse getCourseById(@PathVariable Long id) {
        return courseService.getCourseById(id);
    }

    // PROTECTED COURSE CONTENT (requires ENROLLED student, owning instructor, or ADMIN)
    @GetMapping("/{id}/content")
    public CourseContentResponse getProtectedCourseContent(@PathVariable Long id) {
        return courseService.getProtectedCourseContent(id);
    }

    // COURSE REVIEWS & RATINGS (Phase 12)
    @GetMapping("/{id}/reviews")
    public List<ReviewResponse> getCourseReviews(@PathVariable Long id) {
        return reviewService.getReviewsForCourse(id);
    }

    @PostMapping("/{id}/reviews")
    public ReviewResponse submitCourseReview(
            @PathVariable Long id,
            @RequestBody ReviewRequest request) {
        return reviewService.submitReview(id, request);
    }

    @DeleteMapping("/{id}/reviews/{reviewId}")
    public ResponseEntity<Void> deleteCourseReview(
            @PathVariable Long id,
            @PathVariable Long reviewId) {
        reviewService.deleteReview(id, reviewId);
        return ResponseEntity.noContent().build();
    }

    // INSTRUCTOR ANALYTICS DASHBOARD (Phase 9)
    @GetMapping("/instructor/analytics")
    public InstructorAnalyticsResponse getInstructorAnalytics(
            @RequestParam(required = false) String instructorId) {
        return courseService.getInstructorAnalytics(instructorId);
    }

    // READ BY INSTRUCTOR ID
    @GetMapping("/by-instructor/{instructorId}")
    public List<CourseResponse> getCoursesByInstructor(@PathVariable String instructorId) {
        return courseService.getCoursesByInstructor(instructorId);
    }

    // ATOMIC SEAT RESERVATION
    @PostMapping("/{id}/reserve-seat")
    public ResponseEntity<Boolean> reserveSeat(@PathVariable Long id) {
        return ResponseEntity.ok(courseService.reserveSeat(id));
    }

    // ATOMIC SEAT RELEASE (Saga Compensation)
    @PostMapping("/{id}/release-seat")
    public ResponseEntity<Boolean> releaseSeat(@PathVariable Long id) {
        return ResponseEntity.ok(courseService.releaseSeat(id));
    }

    // UPDATE
    @PutMapping("/{id}")
    public CourseResponse updateCourse(
            @PathVariable Long id,
            @RequestBody CourseRequest request) {

        return courseService.updateCourse(id, request);
    }

    // DELETE
    @DeleteMapping("/{id}")
    public String deleteCourse(@PathVariable Long id) {
        courseService.deleteCourse(id);
        return "Course deleted successfully";
    }
}