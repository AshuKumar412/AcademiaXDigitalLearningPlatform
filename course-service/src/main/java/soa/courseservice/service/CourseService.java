package soa.courseservice.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import feign.FeignException;
import soa.courseservice.client.EnrollmentClient;
import soa.courseservice.client.PaymentClient;
import soa.courseservice.client.UserClient;
import soa.courseservice.dto.CourseContentResponse;
import soa.courseservice.dto.CourseRequest;
import soa.courseservice.dto.CourseResponse;
import soa.courseservice.dto.CourseSearchResponse;
import soa.courseservice.dto.InstructorAnalyticsResponse;
import soa.courseservice.dto.UserResponse;
import soa.courseservice.exception.CourseNotFoundException;
import soa.courseservice.exception.InstructorValidationException;
import soa.courseservice.exception.UserServiceUnavailableException;
import soa.courseservice.model.Course;
import soa.courseservice.repository.CourseRepository;

@Service
public class CourseService {

    private final CourseRepository courseRepository;
    private final UserClient userClient;
    private final EnrollmentClient enrollmentClient;
    private final PaymentClient paymentClient;

    public CourseService(CourseRepository courseRepository, UserClient userClient) {
        this(courseRepository, userClient, null, null);
    }

    public CourseService(CourseRepository courseRepository, UserClient userClient, EnrollmentClient enrollmentClient) {
        this(courseRepository, userClient, enrollmentClient, null);
    }

    @Autowired
    public CourseService(CourseRepository courseRepository,
                         UserClient userClient,
                         EnrollmentClient enrollmentClient,
                         PaymentClient paymentClient) {
        this.courseRepository = courseRepository;
        this.userClient = userClient;
        this.enrollmentClient = enrollmentClient;
        this.paymentClient = paymentClient;
    }

    // CREATE - validates instructor exists via User Service and has INSTRUCTOR role
    public CourseResponse createCourse(CourseRequest request) {

        String instructorId = request.getInstructorId();

        // If the current user is an INSTRUCTOR, force instructorId to their own identity
        if (isCurrentUserInstructor()) {
            String currentUser = getCurrentUser();
            if (currentUser != null && !currentUser.isBlank()) {
                instructorId = currentUser;
            }
        }

        // Validate instructorId is present
        if (instructorId == null || instructorId.isBlank()) {
            throw new InstructorValidationException(
                    "instructorId is required when creating a course", 400);
        }

        // Validate instructor via User Service
        UserResponse instructor = fetchAndValidateInstructor(instructorId);

        Course course = new Course();
        course.setTitle(request.getTitle());
        // Use the verified name from User Service, not the untrusted request body
        course.setInstructor(instructor.getName());
        course.setInstructorId(instructorId);
        course.setCapacity(request.getCapacity());
        course.setStatus(request.getStatus() != null ? request.getStatus().toUpperCase() : "OPEN");
        course.setEnrollmentDeadline(request.getEnrollmentDeadline());
        course.setCategory(request.getCategory() != null && !request.getCategory().isBlank() ? request.getCategory().trim() : null);
        if (request.getPrice() != null) {
            course.setPrice(request.getPrice());
        }
        course.setDescription(request.getDescription());
        course.setThumbnail(request.getThumbnail());
        course.setSyllabus(request.getSyllabus());
        course.setDuration(request.getDuration());
        if (request.getFeaturedFlag() != null && isCurrentUserAdmin()) {
            course.setFeaturedFlag(request.getFeaturedFlag());
        }
        // Instructor-created courses start as DRAFT (or SUBMITTED if requested); Admin-created courses are PUBLISHED
        if (isCurrentUserInstructor() && !isCurrentUserAdmin()) {
            String reqApproval = request.getApprovalStatus() != null ? request.getApprovalStatus().trim().toUpperCase() : "DRAFT";
            course.setApprovalStatus("SUBMITTED".equals(reqApproval) ? "SUBMITTED" : "DRAFT");
        } else {
            String reqApproval = request.getApprovalStatus() != null ? request.getApprovalStatus().trim().toUpperCase() : "PUBLISHED";
            course.setApprovalStatus(reqApproval);
        }
        course.setEnrolledCount(0);

        Course savedCourse = courseRepository.save(course);
        return convertToResponse(savedCourse);
    }

    /**
     * Fetches user details from User Service via Feign and validates:
     * 1. The user exists (404 if not)
     * 2. The user has the INSTRUCTOR role (400 if STUDENT or ADMIN)
     *
     * @param instructorId the userId to look up in User Service
     * @return the validated UserResponse with instructor details
     * @throws InstructorValidationException if the user doesn't exist or is not an INSTRUCTOR
     * @throws UserServiceUnavailableException if User Service cannot be reached
     */
    UserResponse fetchAndValidateInstructor(String instructorId) {
        ResponseEntity<UserResponse> response;
        try {
            response = userClient.getUserById(instructorId);
        } catch (FeignException.NotFound e) {
            throw new InstructorValidationException(
                    "Instructor not found with id: " + instructorId, 404);
        } catch (FeignException e) {
            throw new UserServiceUnavailableException(
                    "User Service is unavailable. Cannot validate instructor. Please try again later.", e);
        } catch (Exception e) {
            throw new UserServiceUnavailableException(
                    "User Service is unavailable. Cannot validate instructor. Please try again later.", e);
        }

        if (response == null || response.getBody() == null) {
            throw new InstructorValidationException(
                    "Instructor not found with id: " + instructorId, 404);
        }

        UserResponse user = response.getBody();

        // Validate the user has the INSTRUCTOR role
        String role = user.getRole();
        if (role == null || !role.trim().equalsIgnoreCase("INSTRUCTOR")) {
            String actualRole = (role != null) ? role.trim().toUpperCase() : "UNKNOWN";
            throw new InstructorValidationException(
                    "User '" + instructorId + "' has role " + actualRole
                            + " but only users with INSTRUCTOR role can be assigned to courses", 400);
        }

        return user;
    }

    // READ ALL (public/student see only PUBLISHED; ADMIN/INSTRUCTOR see all)
    public List<CourseResponse> getAllCourses() {
        boolean publishedOnly = !isCurrentUserAdmin() && !isCurrentUserInstructor();
        return courseRepository.findAll().stream()
                .filter(c -> !publishedOnly || "PUBLISHED".equalsIgnoreCase(c.getApprovalStatus()))
                .map(this::convertToResponse)
                .toList();
    }

    // SMART SEARCH, FILTER, SORT & PAGINATION
    public CourseSearchResponse searchCourses(
            String q,
            String instructor,
            String category,
            boolean availableOnly,
            String sortBy,
            String sortDir,
            int page,
            int size) {

        if (page < 0) {
            throw new IllegalArgumentException("page must be >= 0");
        }
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("size must be between 1 and 100");
        }

        Set<String> allowedSortFields = Set.of("id", "title", "instructor", "capacity", "enrolledCount", "category");
        String resolvedSort = (sortBy != null && allowedSortFields.contains(sortBy)) ? sortBy : "title";
        Sort.Direction direction = "desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC;

        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, resolvedSort));

        String normalizedQ = (q != null && !q.isBlank()) ? q.trim() : null;
        String normalizedInstructor = (instructor != null && !instructor.isBlank() && !"ALL".equalsIgnoreCase(instructor))
                ? instructor.trim() : null;
        String normalizedCategory = (category != null && !category.isBlank() && !"ALL".equalsIgnoreCase(category))
                ? category.trim() : null;

        boolean publishedOnly = !isCurrentUserAdmin() && !isCurrentUserInstructor();
        Page<Course> result = courseRepository.searchCourses(
                normalizedQ, normalizedInstructor, normalizedCategory, availableOnly, publishedOnly, pageable);

        List<CourseResponse> content = result.getContent().stream()
                .map(this::convertToResponse)
                .toList();

        return new CourseSearchResponse(
                content,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages());
    }

    public List<String> getCategories() {
        return courseRepository.findDistinctCategories();
    }

    // READ BY ID — non-PUBLISHED courses return 404 to public/students and non-owning instructors
    public CourseResponse getCourseById(Long id) {
        Course course = courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException("Course not found with id: " + id));
        if (!"PUBLISHED".equalsIgnoreCase(course.getApprovalStatus()) && !canViewUnpublishedCourse(course)) {
            throw new CourseNotFoundException("Course not found with id: " + id);
        }
        return convertToResponse(course);
    }

    private boolean canViewUnpublishedCourse(Course course) {
        if (isCurrentUserAdmin()) {
            return true;
        }
        if (isCurrentUserInstructor()) {
            return isCourseOwnedByCurrentUser(course);
        }
        return false;
    }

    // PROTECTED COURSE CONTENT ACCESS (Phase 11)
    public CourseContentResponse getProtectedCourseContent(Long id) {
        Course course = courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException("Course not found with id: " + id));

        String currentUser = getCurrentUser();
        if (currentUser == null || currentUser.isBlank()) {
            throw new AccessDeniedException("Authentication is required to access course content");
        }

        String accessRole;
        if (isCurrentUserAdmin()) {
            accessRole = "ADMIN";
        } else if (isCurrentUserInstructor() && isCourseOwnedByCurrentUser(course)) {
            accessRole = "INSTRUCTOR";
        } else {
            if (!"PUBLISHED".equalsIgnoreCase(course.getApprovalStatus())) {
                throw new CourseNotFoundException("Course not found with id: " + id);
            }
            Boolean enrolled = false;
            if (enrollmentClient != null) {
                try {
                    enrolled = enrollmentClient.hasEnrolledAccess(id, currentUser);
                } catch (Exception e) {
                    throw new AccessDeniedException("Unable to verify enrollment for course " + id);
                }
            }
            if (!Boolean.TRUE.equals(enrolled)) {
                throw new AccessDeniedException("You must be enrolled in this course to access protected content");
            }
            accessRole = "ENROLLED_STUDENT";
        }

        CourseContentResponse content = new CourseContentResponse();
        content.setCourseId(course.getId());
        content.setTitle(course.getTitle());
        content.setInstructor(course.getInstructor());
        content.setDuration(course.getDuration());
        content.setSyllabus(course.getSyllabus());
        content.setDescription(course.getDescription());
        content.setAccessGranted(true);
        content.setAccessRole(accessRole);
        return content;
    }

    private boolean isCourseOwnedByCurrentUser(Course course) {
        String currentUser = getCurrentUser();
        if (currentUser == null || course.getInstructorId() == null) {
            return false;
        }
        if (course.getInstructorId().equalsIgnoreCase(currentUser)) {
            return true;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getDetails() instanceof io.jsonwebtoken.Claims claims) {
            String claimUserId = claims.get("userId", String.class);
            Object claimId = claims.get("id");
            if (claimUserId != null && course.getInstructorId().equalsIgnoreCase(claimUserId)) {
                return true;
            }
            if (claimId != null && course.getInstructorId().equalsIgnoreCase(String.valueOf(claimId))) {
                return true;
            }
        }
        return false;
    }

    // READ BY INSTRUCTOR ID
    public List<CourseResponse> getCoursesByInstructor(String instructorId) {
        // If caller is an instructor, ensure they can only query their own courses
        if (isCurrentUserInstructor()) {
            String currentUser = getCurrentUser();
            if (currentUser != null && !currentUser.equalsIgnoreCase(instructorId)) {
                throw new AccessDeniedException("Instructors can only view courses they manage");
            }
        }

        return courseRepository.findByInstructorId(instructorId).stream()
                .map(this::convertToResponse)
                .toList();
    }

    // INSTRUCTOR ANALYTICS DASHBOARD (Phase 9)
    public InstructorAnalyticsResponse getInstructorAnalytics(String requestedInstructorId) {
        if (!isCurrentUserAdmin() && !isCurrentUserInstructor()) {
            throw new AccessDeniedException("Only instructors or admins can view instructor analytics");
        }
        String targetInstructorId = getCurrentUser();
        if (isCurrentUserAdmin() && requestedInstructorId != null && !requestedInstructorId.isBlank()) {
            targetInstructorId = requestedInstructorId.trim();
        }
        if (targetInstructorId == null || targetInstructorId.isBlank()) {
            throw new AccessDeniedException("Unable to resolve instructor identity");
        }

        List<Course> courses = courseRepository.findByInstructorId(targetInstructorId);
        InstructorAnalyticsResponse response = new InstructorAnalyticsResponse();
        response.setInstructorId(targetInstructorId);
        response.setTotalCourses(courses.size());

        int publishedCount = 0;
        int totalEnrolled = 0;
        int totalCap = 0;
        int totalReviews = 0;
        double weightedRatingSum = 0.0;
        List<Long> courseIds = new ArrayList<>();

        for (Course c : courses) {
            courseIds.add(c.getId());
            if ("PUBLISHED".equalsIgnoreCase(c.getApprovalStatus())) {
                publishedCount++;
            }
            totalEnrolled += c.getEnrolledCount();
            totalCap += c.getCapacity();
            totalReviews += c.getReviewCount();
            weightedRatingSum += c.getAverageRating() * c.getReviewCount();
        }

        response.setPublishedCourses(publishedCount);
        response.setTotalEnrolledStudents(totalEnrolled);
        response.setTotalCapacity(totalCap);
        response.setTotalReviews(totalReviews);
        response.setAverageRating(totalReviews == 0 ? 0.0 : Math.round((weightedRatingSum / totalReviews) * 100.0) / 100.0);

        BigDecimal totalRevenue = BigDecimal.ZERO;
        int verifiedPurchases = 0;
        Map<String, BigDecimal> revenueByCourse = Map.of();

        if (!courseIds.isEmpty() && paymentClient != null) {
            try {
                Map<String, Object> revData = paymentClient.getRevenueByCourses(courseIds);
                if (revData != null) {
                    if (revData.get("totalRevenue") != null) {
                        totalRevenue = new BigDecimal(String.valueOf(revData.get("totalRevenue")));
                    }
                    if (revData.get("verifiedPurchases") instanceof Number n) {
                        verifiedPurchases = n.intValue();
                    }
                    if (revData.get("revenueByCourse") instanceof Map<?, ?> rawMap) {
                        Map<String, BigDecimal> parsed = new java.util.HashMap<>();
                        for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
                            if (entry.getKey() != null && entry.getValue() != null) {
                                parsed.put(String.valueOf(entry.getKey()), new BigDecimal(String.valueOf(entry.getValue())));
                            }
                        }
                        revenueByCourse = parsed;
                    }
                }
            } catch (Exception ignored) {
                // Keep zero revenue if payment-service is unreachable; never fabricate data
            }
        }

        response.setTotalRevenue(totalRevenue);
        response.setVerifiedPurchases(verifiedPurchases);

        List<InstructorAnalyticsResponse.CourseMetric> metrics = new ArrayList<>();
        for (Course c : courses) {
            InstructorAnalyticsResponse.CourseMetric m = new InstructorAnalyticsResponse.CourseMetric();
            m.setCourseId(c.getId());
            m.setTitle(c.getTitle());
            m.setApprovalStatus(c.getApprovalStatus());
            m.setEnrolledCount(c.getEnrolledCount());
            m.setCapacity(c.getCapacity());
            m.setAverageRating(c.getAverageRating());
            m.setReviewCount(c.getReviewCount());
            m.setRevenue(revenueByCourse.getOrDefault(String.valueOf(c.getId()), BigDecimal.ZERO));
            metrics.add(m);
        }
        response.setCourses(metrics);
        return response;
    }

    // ATOMIC SEAT RESERVATION (Concurrency-safe)
    @Transactional
    public boolean reserveSeat(Long id) {
        Course course = courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException("Course not found with id: " + id));

        if ("CLOSED".equalsIgnoreCase(course.getStatus())) {
            throw new IllegalStateException("Course registration is closed for course " + id);
        }

        if (course.getEnrollmentDeadline() != null && course.getEnrollmentDeadline().isBefore(LocalDateTime.now())) {
            throw new IllegalStateException("Course enrollment deadline has passed for course " + id);
        }

        int updatedRows = courseRepository.atomicReserveSeat(id);
        if (updatedRows == 0) {
            throw new IllegalStateException("Course capacity reached. Maximum capacity is " + course.getCapacity());
        }

        return true;
    }

    // ATOMIC SEAT RELEASE (Compensation / Rollback)
    @Transactional
    public boolean releaseSeat(Long id) {
        courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException("Course not found with id: " + id));

        courseRepository.atomicReleaseSeat(id);
        return true;
    }

    // UPDATE - enforces instructor ownership (ADMIN can update any course)
    public CourseResponse updateCourse(Long id, CourseRequest request) {
        Course course = courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException("Course not found with id: " + id));

        // Enforce ownership: Instructor can only update their own courses
        if (!isCurrentUserAdmin() && isCurrentUserInstructor()) {
            String currentUser = getCurrentUser();
            if (currentUser != null && course.getInstructorId() != null && !course.getInstructorId().equalsIgnoreCase(currentUser)) {
                boolean isOwn = false;
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.getDetails() instanceof io.jsonwebtoken.Claims claims) {
                    String claimUserId = claims.get("userId", String.class);
                    Object claimId = claims.get("id");
                    if (claimUserId != null && course.getInstructorId().equalsIgnoreCase(claimUserId)) {
                        isOwn = true;
                    } else if (claimId != null && course.getInstructorId().equalsIgnoreCase(String.valueOf(claimId))) {
                        isOwn = true;
                    }
                }
                if (!isOwn) {
                    throw new AccessDeniedException("Instructors can only modify their own courses");
                }
            }
        }

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            course.setTitle(request.getTitle());
        }
        if (request.getInstructor() != null && !request.getInstructor().isBlank()) {
            course.setInstructor(request.getInstructor());
        }
        if (request.getInstructorId() != null && !request.getInstructorId().isBlank()) {
            course.setInstructorId(request.getInstructorId());
        }
        if (request.getCapacity() > 0) {
            course.setCapacity(request.getCapacity());
        }
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            course.setStatus(request.getStatus().toUpperCase());
        }
        if (request.getEnrollmentDeadline() != null) {
            course.setEnrollmentDeadline(request.getEnrollmentDeadline());
        }
        if (request.getCategory() != null) {
            course.setCategory(request.getCategory().isBlank() ? null : request.getCategory().trim());
        }
        if (request.getPrice() != null) {
            course.setPrice(request.getPrice());
        }
        if (request.getDescription() != null) {
            course.setDescription(request.getDescription().isBlank() ? null : request.getDescription().trim());
        }
        if (request.getThumbnail() != null) {
            course.setThumbnail(request.getThumbnail().isBlank() ? null : request.getThumbnail().trim());
        }
        if (request.getSyllabus() != null) {
            course.setSyllabus(request.getSyllabus().isBlank() ? null : request.getSyllabus().trim());
        }
        if (request.getDuration() != null) {
            course.setDuration(request.getDuration().isBlank() ? null : request.getDuration().trim());
        }
        if (request.getFeaturedFlag() != null && isCurrentUserAdmin()) {
            course.setFeaturedFlag(request.getFeaturedFlag());
        }

        return convertToResponse(courseRepository.save(course));
    }

    public List<CourseResponse> getPendingApprovalCourses() {
        return courseRepository.findByApprovalStatusOrderByIdDesc("SUBMITTED").stream()
                .map(this::convertToResponse)
                .toList();
    }

    public List<CourseResponse> getZeroPriceAuditReport() {
        return courseRepository.findAll().stream()
                .filter(c -> c.getPrice() == null || c.getPrice().compareTo(java.math.BigDecimal.ZERO) == 0)
                .map(this::convertToResponse)
                .toList();
    }

    public CourseResponse submitForReview(Long id) {
        Course course = courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException("Course not found with id: " + id));
        if (!isCurrentUserAdmin() && isCurrentUserInstructor()) {
            verifyInstructorOwnership(course, "Instructors can only submit their own courses");
        }
        course.setApprovalStatus("SUBMITTED");
        course.setRejectionReason(null);
        return convertToResponse(courseRepository.save(course));
    }

    public CourseResponse approveCourse(Long id) {
        Course course = courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException("Course not found with id: " + id));
        course.setApprovalStatus("PUBLISHED");
        course.setRejectionReason(null);
        return convertToResponse(courseRepository.save(course));
    }

    public CourseResponse rejectCourse(Long id, String reason) {
        Course course = courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException("Course not found with id: " + id));
        course.setApprovalStatus("REJECTED");
        course.setRejectionReason(reason != null && !reason.isBlank() ? reason.trim() : "Rejected by administrator");
        return convertToResponse(courseRepository.save(course));
    }

    private void verifyInstructorOwnership(Course course, String message) {
        String currentUser = getCurrentUser();
        if (currentUser != null && course.getInstructorId() != null && !course.getInstructorId().equalsIgnoreCase(currentUser)) {
            boolean isOwn = false;
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getDetails() instanceof io.jsonwebtoken.Claims claims) {
                String claimUserId = claims.get("userId", String.class);
                Object claimId = claims.get("id");
                if (claimUserId != null && course.getInstructorId().equalsIgnoreCase(claimUserId)) {
                    isOwn = true;
                } else if (claimId != null && course.getInstructorId().equalsIgnoreCase(String.valueOf(claimId))) {
                    isOwn = true;
                }
            }
            if (!isOwn) {
                throw new AccessDeniedException(message);
            }
        }
    }

    // DELETE - enforces instructor ownership (ADMIN can delete any course)
    public void deleteCourse(Long id) {
        Course course = courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException("Course not found with id: " + id));

        // Enforce ownership: Instructor can only delete their own courses
        if (!isCurrentUserAdmin() && isCurrentUserInstructor()) {
            String currentUser = getCurrentUser();
            if (currentUser != null && course.getInstructorId() != null && !course.getInstructorId().equalsIgnoreCase(currentUser)) {
                boolean isOwn = false;
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.getDetails() instanceof io.jsonwebtoken.Claims claims) {
                    String claimUserId = claims.get("userId", String.class);
                    Object claimId = claims.get("id");
                    if (claimUserId != null && course.getInstructorId().equalsIgnoreCase(claimUserId)) {
                        isOwn = true;
                    } else if (claimId != null && course.getInstructorId().equalsIgnoreCase(String.valueOf(claimId))) {
                        isOwn = true;
                    }
                }
                if (!isOwn) {
                    throw new AccessDeniedException("Instructors can only delete their own courses");
                }
            }
        }

        courseRepository.delete(course);
    }

    private String getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return null;
    }

    public boolean isCurrentUserAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            boolean hasAdminAuthority = auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ADMIN"));
            if (hasAdminAuthority) {
                return true;
            }
            if (auth.getDetails() instanceof io.jsonwebtoken.Claims claims) {
                Object roleClaim = claims.get("role");
                if ("ADMIN".equalsIgnoreCase(String.valueOf(roleClaim)) || "ROLE_ADMIN".equalsIgnoreCase(String.valueOf(roleClaim))) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isCurrentUserInstructor() {
        if (isCurrentUserAdmin()) {
            return false;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_INSTRUCTOR") || a.getAuthority().equals("INSTRUCTOR"));
        }
        return false;
    }

    private CourseResponse convertToResponse(Course course) {
        CourseResponse response = new CourseResponse();
        response.setId(course.getId());
        response.setTitle(course.getTitle());
        response.setInstructor(course.getInstructor());
        response.setInstructorId(course.getInstructorId());
        response.setCapacity(course.getCapacity());
        response.setEnrolledCount(course.getEnrolledCount());
        response.setAvailableSeats(Math.max(0, course.getCapacity() - course.getEnrolledCount()));
        response.setStatus(course.getStatus() != null ? course.getStatus() : "OPEN");
        response.setEnrollmentDeadline(course.getEnrollmentDeadline());
        response.setCategory(course.getCategory());
        response.setPrice(course.getPrice());
        response.setDescription(course.getDescription());
        response.setThumbnail(course.getThumbnail());
        response.setApprovalStatus(course.getApprovalStatus());
        // Only expose rejectionReason to ADMIN or owning INSTRUCTOR
        if (canViewUnpublishedCourse(course)) {
            response.setRejectionReason(course.getRejectionReason());
        } else {
            response.setRejectionReason(null);
        }
        response.setFeaturedFlag(course.isFeaturedFlag());
        response.setSyllabus(course.getSyllabus());
        response.setDuration(course.getDuration());
        response.setAverageRating(course.getAverageRating());
        response.setReviewCount(course.getReviewCount());
        // Compute availability label
        int available = Math.max(0, course.getCapacity() - course.getEnrolledCount());
        if (available == 0) {
            response.setAvailability("FULL");
        } else if (available <= 5) {
            response.setAvailability("FEW_SEATS_LEFT");
        } else {
            response.setAvailability("AVAILABLE");
        }
        return response;
    }
}
