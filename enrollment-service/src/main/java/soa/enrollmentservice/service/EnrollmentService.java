package soa.enrollmentservice.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import soa.enrollmentservice.client.CourseClient;
import soa.enrollmentservice.client.PaymentClient;
import soa.enrollmentservice.client.UserClient;
import soa.enrollmentservice.dto.CourseClientResponse;
import soa.enrollmentservice.dto.EnrollmentRequest;
import soa.enrollmentservice.dto.EnrollmentResponse;
import soa.enrollmentservice.dto.PaymentClientRequest;
import soa.enrollmentservice.dto.PaymentClientResponse;
import soa.enrollmentservice.dto.StudentDashboardResponse;
import soa.enrollmentservice.dto.UserClientResponse;
import soa.enrollmentservice.dto.WaitlistResponse;
import soa.enrollmentservice.exception.EnrollmentNotFoundException;
import soa.enrollmentservice.model.Enrollment;
import soa.enrollmentservice.model.WaitlistEntry;
import soa.enrollmentservice.repository.EnrollmentRepository;

@Service
public class EnrollmentService {

    private static final Logger log = LoggerFactory.getLogger(EnrollmentService.class);

    private final EnrollmentRepository enrollmentRepository;
    private final CourseClient courseClient;
    private final PaymentClient paymentClient;
    private final UserClient userClient;
    private final NotificationService notificationService;
    private final WaitlistService waitlistService;

    @Value("${tuition.default-amount:500.00}")
    private BigDecimal defaultTuitionAmount = new BigDecimal("500.00");

    @Value("${spring.profiles.active:}")
    private String activeProfiles = "";

    @Value("${academiax.enrollment.pending-expiry-minutes:30}")
    private int pendingPaymentExpiryMinutes = 30;

    public EnrollmentService(EnrollmentRepository enrollmentRepository,
                             CourseClient courseClient,
                             PaymentClient paymentClient,
                             UserClient userClient) {
        this(enrollmentRepository, courseClient, paymentClient, userClient, null, null);
    }

    public EnrollmentService(EnrollmentRepository enrollmentRepository,
                             CourseClient courseClient,
                             PaymentClient paymentClient,
                             UserClient userClient,
                             NotificationService notificationService) {
        this(enrollmentRepository, courseClient, paymentClient, userClient, notificationService, null);
    }

    @Autowired
    public EnrollmentService(EnrollmentRepository enrollmentRepository,
                             CourseClient courseClient,
                             PaymentClient paymentClient,
                             UserClient userClient,
                             NotificationService notificationService,
                             WaitlistService waitlistService) {
        this.enrollmentRepository = enrollmentRepository;
        this.courseClient = courseClient;
        this.paymentClient = paymentClient;
        this.userClient = userClient;
        this.notificationService = notificationService;
        this.waitlistService = waitlistService;
    }

    // ==========================================
    // SAGA ORCHESTRATION: CREATE ENROLLMENT
    // ==========================================
    public EnrollmentResponse createEnrollment(EnrollmentRequest request) {

        String requestedStudentId = request.getStudentId();
        String studentId = requestedStudentId;

        // Enforce authenticated student identity: canonical studentId comes from JWT principal
        if (isCurrentUserStudent()) {
            String currentUser = getCurrentUser();
            if (currentUser == null || currentUser.isBlank()) {
                throw new AccessDeniedException("Authenticated student identity is required");
            }
            if (requestedStudentId != null && !requestedStudentId.isBlank()
                    && !requestedStudentId.equalsIgnoreCase(currentUser)) {
                boolean isOwnId = false;
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.getDetails() instanceof io.jsonwebtoken.Claims claims) {
                    String claimUserId = claims.get("userId", String.class);
                    Object claimId = claims.get("id");
                    String claimUsername = claims.get("username", String.class);
                    if ((claimUserId != null && requestedStudentId.equalsIgnoreCase(claimUserId))
                            || (claimId != null && requestedStudentId.equalsIgnoreCase(String.valueOf(claimId)))
                            || (claimUsername != null && requestedStudentId.equalsIgnoreCase(claimUsername))) {
                        isOwnId = true;
                    }
                }
                if (!isOwnId) {
                    try {
                        UserClientResponse profile = userClient.getUserById(currentUser).getBody();
                        if (profile != null && (
                                requestedStudentId.equalsIgnoreCase(profile.getStudentId())
                                || requestedStudentId.equalsIgnoreCase(profile.getUserId())
                                || requestedStudentId.equalsIgnoreCase(profile.getEmail())
                                || (profile.getId() != null && requestedStudentId.equalsIgnoreCase(String.valueOf(profile.getId())))
                        )) {
                            isOwnId = true;
                        }
                    } catch (Exception ignored) {
                    }
                }
                if (!isOwnId) {
                    throw new AccessDeniedException("Students can only enroll themselves");
                }
            }
            // Canonical identity always binds to the authenticated principal
            studentId = currentUser;
        }

        // 1. Validate student
        if (studentId == null || studentId.isBlank()) {
            throw new IllegalArgumentException("studentId is required");
        }
        Boolean studentExists = null;
        try {
            studentExists = userClient.existsById(studentId).getBody();
        } catch (Exception e) {
            if (!isCurrentUserStudent()) {
                throw new RuntimeException("User Service unavailable: " + e.getMessage());
            }
            log.warn("User Service lookup unavailable for authenticated student {}: {}", studentId, e.getMessage());
        }
        if ((studentExists == null || !studentExists) && !isCurrentUserStudent()) {
            throw new IllegalArgumentException("Student '" + studentId + "' does not exist. Please create the student first.");
        }

        // 2. Validate course
        if (request.getCourseId() == null) {
            throw new IllegalArgumentException("courseId is required");
        }
        CourseClientResponse course;
        try {
            course = courseClient.getCourseById(request.getCourseId());
        } catch (Exception e) {
            throw new IllegalArgumentException("Course '" + request.getCourseId() + "' does not exist.");
        }
        if (course == null) {
            throw new IllegalArgumentException("Course '" + request.getCourseId() + "' does not exist.");
        }

        // 3. Check for existing enrollment for this student and course
        Optional<Enrollment> existingOpt = enrollmentRepository.findByStudentIdAndCourseId(studentId, request.getCourseId());
        Enrollment enrollment;

        if (existingOpt.isPresent()) {
            Enrollment existing = existingOpt.get();
            // Active or pending enrollment already exists
            if ("ENROLLED".equalsIgnoreCase(existing.getStatus()) || "COMPLETED".equalsIgnoreCase(existing.getStatus())) {
                throw new IllegalStateException("Student '" + studentId + "' is already enrolled in course " + request.getCourseId());
            } else if ("PENDING_PAYMENT".equalsIgnoreCase(existing.getStatus())) {
                if (request.getIdempotencyKey() != null && request.getIdempotencyKey().equals(existing.getIdempotencyKey())) {
                    return convertToResponse(existing);
                }
                throw new IllegalStateException("Student '" + studentId + "' already has a pending enrollment in course " + request.getCourseId() + ". Please complete tuition payment.");
            } else {
                // PAYMENT_FAILED or CANCELLED: reuse existing row for retry
                enrollment = existing;
            }
        } else {
            enrollment = new Enrollment();
            enrollment.setStudentId(studentId);
            enrollment.setCourseId(request.getCourseId());
        }

        String idempotencyKey = request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()
                ? request.getIdempotencyKey()
                : "ENR-" + UUID.randomUUID();
        enrollment.setIdempotencyKey(idempotencyKey);

        // 4. STEP 1: Atomically reserve seat in Course Service (with waitlist fallback)
        try {
            courseClient.reserveSeat(request.getCourseId());
            enrollment.setSeatReserved(true);
        } catch (Exception e) {
            String reason = e.getMessage() != null ? e.getMessage() : "No seats available";
            String lowerReason = reason.toLowerCase();
            if (waitlistService != null && (lowerReason.contains("capacity") || lowerReason.contains("seat")
                    || lowerReason.contains("full") || lowerReason.contains("closed"))) {
                WaitlistResponse wlEntry = waitlistService.addToWaitlist(request.getCourseId(), studentId);
                EnrollmentResponse waitlistedResponse = new EnrollmentResponse();
                waitlistedResponse.setStudentId(studentId);
                waitlistedResponse.setCourseId(request.getCourseId());
                waitlistedResponse.setStatus("WAITLISTED");
                waitlistedResponse.setFailureReason("Course is full. You are #" + wlEntry.getPosition() + " on the waitlist.");
                return waitlistedResponse;
            }
            throw new IllegalStateException("Course capacity reached or registration closed: " + reason);
        }

        // 5. STEP 2: Persist enrollment in PENDING_PAYMENT
        enrollment.setStatus("PENDING_PAYMENT");
        enrollment.setFailureReason(null);
        Enrollment savedEnrollment = enrollmentRepository.save(enrollment);

        // testScenario is ONLY for dev/test; strip it in production
        String profiles = activeProfiles != null ? activeProfiles : "";
        if (request.getTestScenario() != null && !profiles.contains("dev") && !profiles.contains("test")) {
            request.setTestScenario(null);
        }

        // autoPay is restricted to free courses (price=0) or admin-only
        if (Boolean.TRUE.equals(request.getAutoPay())
                && !isCurrentUserAdmin()
                && course.getPrice() != null
                && course.getPrice().compareTo(BigDecimal.ZERO) > 0) {
            // Release seat since we reserved it in step 1
            compensateSeatReservation(savedEnrollment, "autoPay not permitted for paid courses");
            enrollmentRepository.delete(savedEnrollment);
            throw new IllegalArgumentException("autoPay is only allowed for free courses. For paid courses, please submit payment proof through the payment portal.");
        }

        // If autoPay is not requested, return the PENDING_PAYMENT enrollment with seat reserved
        if (!Boolean.TRUE.equals(request.getAutoPay())) {
            notifySafe(
                    savedEnrollment.getStudentId(),
                    "Enrollment Created — Payment Pending",
                    "Your enrollment #" + savedEnrollment.getId() + " for '" + course.getTitle() + "' is awaiting tuition payment.",
                    "ENROLLMENT",
                    "ENR-CREATED-" + savedEnrollment.getId()
            );
            return convertToResponse(savedEnrollment);
        }

        // 6. STEP 3: Auto-Initiate Payment with Payment Service (if autoPay requested)
        PaymentClientResponse paymentResponse = null;
        try {
            PaymentClientRequest paymentRequest = new PaymentClientRequest();
            paymentRequest.setEnrollmentId(savedEnrollment.getId());
            BigDecimal paymentAmount = (course.getPrice() != null && course.getPrice().compareTo(BigDecimal.ZERO) > 0)
                    ? course.getPrice()
                    : defaultTuitionAmount;
            paymentRequest.setAmount(paymentAmount);
            paymentRequest.setIdempotencyKey("PAY-" + savedEnrollment.getId() + "-" + idempotencyKey);
            paymentRequest.setTestScenario(request.getTestScenario());
            paymentRequest.setPaymentMethod("CARD");

            paymentResponse = paymentClient.createPayment(paymentRequest);

        } catch (Exception e) {
            log.error("Payment Service error or timeout during enrollment {}: {}", savedEnrollment.getId(), e.getMessage());
            savedEnrollment.setFailureReason("Payment pending reconciliation: " + e.getMessage());
            enrollmentRepository.save(savedEnrollment);
            throw new RuntimeException("Payment processing error or timeout. Enrollment is held in PENDING_PAYMENT for recovery: " + e.getMessage());
        }

        // 7. STEP 4: Evaluate Payment Outcome
        if (paymentResponse != null && ("SUCCESS".equalsIgnoreCase(paymentResponse.getPaymentStatus()) || "PAID".equalsIgnoreCase(paymentResponse.getPaymentStatus()))) {
            savedEnrollment.setStatus("ENROLLED");
            savedEnrollment.setFailureReason(null);
            Enrollment confirmedEnrollment = enrollmentRepository.save(savedEnrollment);
            return convertToResponse(confirmedEnrollment);

        } else if (paymentResponse != null && "FAILED".equalsIgnoreCase(paymentResponse.getPaymentStatus())) {
            compensateSeatReservation(savedEnrollment, "Payment was rejected by provider");
            savedEnrollment.setStatus("PAYMENT_FAILED");
            savedEnrollment.setFailureReason("Payment was rejected by provider");
            enrollmentRepository.save(savedEnrollment);
            throw new IllegalStateException("Payment failed for enrollment: Payment rejected by provider");

        } else {
            savedEnrollment.setFailureReason("Payment status unknown. Awaiting reconciliation.");
            enrollmentRepository.save(savedEnrollment);
            return convertToResponse(savedEnrollment);
        }
    }

    // ==========================================
    // CONFIRM PAYMENT NOTIFICATION FROM PAYMENT SERVICE
    // ==========================================
    @Transactional
    public EnrollmentResponse confirmPayment(Long id, String paymentStatus) {
        Enrollment enrollment = enrollmentRepository.findById(id)
                .orElseThrow(() -> new EnrollmentNotFoundException("Enrollment not found with id: " + id));

        if ("SUCCESS".equalsIgnoreCase(paymentStatus) || "PAID".equalsIgnoreCase(paymentStatus)) {
            enrollment.setStatus("ENROLLED");
            enrollment.setFailureReason(null);
            notifySafe(
                    enrollment.getStudentId(),
                    "Payment Successful — Enrolled",
                    "Tuition payment confirmed for enrollment #" + enrollment.getId() + ". Your seat is confirmed.",
                    "PAYMENT_SUCCESS",
                    "ENR-PAID-" + enrollment.getId()
            );
        } else if ("FAILED".equalsIgnoreCase(paymentStatus)) {
            compensateSeatReservation(enrollment, "Payment was rejected by provider");
            enrollment.setStatus("PAYMENT_FAILED");
            enrollment.setFailureReason("Payment was rejected by provider");
            notifySafe(
                    enrollment.getStudentId(),
                    "Payment Failed",
                    "Tuition payment failed for enrollment #" + enrollment.getId() + ". Please retry payment.",
                    "PAYMENT_FAILED",
                    "ENR-FAILED-" + enrollment.getId() + "-" + System.currentTimeMillis()
            );
        } else {
            enrollment.setFailureReason("Payment outcome: " + paymentStatus);
        }
        return convertToResponse(enrollmentRepository.save(enrollment));
    }

    // ==========================================
    // SAGA COMPENSATION: RELEASE SEAT
    // ==========================================
    private void compensateSeatReservation(Enrollment enrollment, String reason) {
        if (enrollment.isSeatReserved()) {
            try {
                courseClient.releaseSeat(enrollment.getCourseId());
                enrollment.setSeatReserved(false);
                log.info("Compensated seat reservation for course {} on enrollment {}", enrollment.getCourseId(), enrollment.getId());
            } catch (Exception e) {
                log.error("Failed to release seat for course {} during compensation: {}", enrollment.getCourseId(), e.getMessage());
            }
        }
    }

    // ==========================================
    // SAGA CANCEL & COMPENSATE
    // ==========================================
    @Transactional
    public EnrollmentResponse cancelEnrollment(Long id, String reason) {
        Enrollment enrollment = enrollmentRepository.findById(id)
                .orElseThrow(() -> new EnrollmentNotFoundException("Enrollment not found with id: " + id));

        // Enforce ownership: Students can only cancel their own enrollments
        if (isCurrentUserStudent()) {
            String currentUser = getCurrentUser();
            if (currentUser != null && !enrollment.getStudentId().equalsIgnoreCase(currentUser)) {
                throw new AccessDeniedException("Students can only cancel their own enrollments");
            }
        }

        compensateSeatReservation(enrollment, reason);
        enrollment.setStatus("CANCELLED");
        enrollment.setFailureReason(reason);
        Enrollment saved = enrollmentRepository.save(enrollment);
        notifySafe(
                saved.getStudentId(),
                "Enrollment Cancelled",
                "Enrollment #" + saved.getId() + " has been cancelled.",
                "STATUS_UPDATE",
                "ENR-CANCEL-" + saved.getId()
        );
        promoteNextFromWaitlist(enrollment.getCourseId(), "cancellation of enrollment " + enrollment.getId());
        return convertToResponse(saved);
    }

    // ==========================================
    // SAGA RECONCILIATION
    // ==========================================
    @Transactional
    public EnrollmentResponse reconcileEnrollment(Long id) {
        Enrollment enrollment = enrollmentRepository.findById(id)
                .orElseThrow(() -> new EnrollmentNotFoundException("Enrollment not found with id: " + id));

        if ("ENROLLED".equalsIgnoreCase(enrollment.getStatus()) || "CANCELLED".equalsIgnoreCase(enrollment.getStatus())) {
            return convertToResponse(enrollment);
        }

        try {
            PaymentClientResponse payment = paymentClient.reconcilePayment(id);
            if (payment != null && ("SUCCESS".equalsIgnoreCase(payment.getPaymentStatus()) || "PAID".equalsIgnoreCase(payment.getPaymentStatus()))) {
                enrollment.setStatus("ENROLLED");
                enrollment.setFailureReason(null);
            } else if (payment != null && "FAILED".equalsIgnoreCase(payment.getPaymentStatus())) {
                compensateSeatReservation(enrollment, "Payment confirmed failed during reconciliation");
                enrollment.setStatus("PAYMENT_FAILED");
                enrollment.setFailureReason("Payment confirmed failed during reconciliation");
            }
        } catch (Exception e) {
            log.warn("Reconciliation attempt for enrollment {} could not verify payment: {}", id, e.getMessage());
        }

        return convertToResponse(enrollmentRepository.save(enrollment));
    }

    // ==========================================
    // SCHEDULED RECOVERY & EXPIRY WORKER
    // ==========================================
    @Scheduled(fixedDelay = 60000, initialDelay = 30000)
    @Transactional
    public void recoverPendingEnrollments() {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(pendingPaymentExpiryMinutes);
        List<Enrollment> pending = enrollmentRepository.findByStatusAndCreatedAtBefore("PENDING_PAYMENT", cutoff);

        for (Enrollment enrollment : pending) {
            log.info("Running automated expiry/recovery for pending enrollment {}", enrollment.getId());
            try {
                EnrollmentResponse reconciled = reconcileEnrollment(enrollment.getId());
                if ("PENDING_PAYMENT".equalsIgnoreCase(reconciled.getStatus())) {
                    // Payment was never completed within the expiry window -> expire & release seat
                    compensateSeatReservation(enrollment, "Pending payment expired after " + pendingPaymentExpiryMinutes + " minutes");
                    enrollment.setStatus("CANCELLED");
                    enrollment.setFailureReason("Pending payment expired after " + pendingPaymentExpiryMinutes + " minutes");
                    enrollmentRepository.save(enrollment);
                    notifySafe(
                            enrollment.getStudentId(),
                            "Enrollment Expired",
                            "Enrollment #" + enrollment.getId() + " expired because payment was not completed in time.",
                            "STATUS_UPDATE",
                            "ENR-EXPIRED-" + enrollment.getId()
                    );
                    promoteNextFromWaitlist(enrollment.getCourseId(), "expiry of enrollment " + enrollment.getId());
                }
            } catch (Exception e) {
                log.error("Recovery/expiry failed for enrollment {}: {}", enrollment.getId(), e.getMessage());
            }
        }
    }

    private void promoteNextFromWaitlist(Long courseId, String trigger) {
        if (waitlistService == null) {
            return;
        }
        try {
            WaitlistEntry promoted = waitlistService.promoteNextInWaitlist(courseId);
            if (promoted != null) {
                log.info("Promoted waitlisted student {} for course {} after {}", promoted.getStudentId(), courseId, trigger);
                notifySafe(
                        promoted.getStudentId(),
                        "Waitlist Seat Available",
                        "A seat is now available for course #" + courseId + ". Please complete your enrollment.",
                        "WAITLIST_PROMOTED",
                        "WL-PROMOTED-" + promoted.getId()
                );
            }
        } catch (Exception e) {
            log.warn("Could not promote waitlisted student for course {}: {}", courseId, e.getMessage());
        }
    }

    // STUDENT DASHBOARD AGGREGATION
    public StudentDashboardResponse getStudentDashboard() {
        String currentUser = getCurrentUser();
        if (currentUser == null || currentUser.isBlank()) {
            throw new AccessDeniedException("Authentication required to view student dashboard");
        }

        List<Enrollment> enrollments = enrollmentRepository.findByStudentId(currentUser);

        int totalEnrolled = 0;
        int activeCount = 0;
        int completedCount = 0;
        int pendingPaymentCount = 0;

        List<StudentDashboardResponse.DashboardCourseItem> courseItems = new ArrayList<>();
        List<StudentDashboardResponse.DashboardActivityItem> activityItems = new ArrayList<>();

        for (Enrollment enr : enrollments) {
            String status = enr.getStatus() != null ? enr.getStatus().toUpperCase() : "UNKNOWN";
            if (!"CANCELLED".equals(status)) {
                totalEnrolled++;
            }
            if ("ENROLLED".equals(status)) {
                activeCount++;
            } else if ("COMPLETED".equals(status)) {
                completedCount++;
            } else if ("PENDING_PAYMENT".equals(status)) {
                pendingPaymentCount++;
            }

            String courseTitle = "Course #" + enr.getCourseId();
            String instructor = null;
            try {
                CourseClientResponse course = courseClient.getCourseById(enr.getCourseId());
                if (course != null && course.getTitle() != null) {
                    courseTitle = course.getTitle();
                    instructor = course.getInstructor();
                }
            } catch (Exception e) {
                log.warn("Course Service unavailable while building dashboard for course {}: {}",
                        enr.getCourseId(), e.getMessage());
            }

            StudentDashboardResponse.DashboardCourseItem item = new StudentDashboardResponse.DashboardCourseItem();
            item.setEnrollmentId(enr.getId());
            item.setCourseId(enr.getCourseId());
            item.setCourseTitle(courseTitle);
            item.setInstructor(instructor);
            item.setStatus(status);
            item.setSeatReserved(enr.isSeatReserved());
            item.setEnrollmentDate(enr.getCreatedAt());
            courseItems.add(item);

            StudentDashboardResponse.DashboardActivityItem act = new StudentDashboardResponse.DashboardActivityItem();
            act.setEnrollmentId(enr.getId());
            act.setCourseId(enr.getCourseId());
            act.setCourseTitle(courseTitle);
            act.setStatus(status);
            act.setMessage(enr.getFailureReason() != null ? enr.getFailureReason() : "Status: " + status);
            act.setTimestamp(enr.getUpdatedAt() != null ? enr.getUpdatedAt() : enr.getCreatedAt());
            activityItems.add(act);
        }

        activityItems.sort(Comparator.comparing(
                StudentDashboardResponse.DashboardActivityItem::getTimestamp,
                Comparator.nullsLast(Comparator.reverseOrder())));

        StudentDashboardResponse dashboard = new StudentDashboardResponse();
        dashboard.setStudentId(currentUser);
        dashboard.setTotalEnrolledCourses(totalEnrolled);
        dashboard.setActiveEnrollments(activeCount);
        dashboard.setCompletedCourses(completedCount);
        dashboard.setPendingPayments(pendingPaymentCount);
        dashboard.setCourses(courseItems);
        dashboard.setRecentActivity(activityItems);
        return dashboard;
    }

    private void notifySafe(String userId, String title, String message, String type, String referenceKey) {
        if (notificationService == null) {
            return;
        }
        try {
            notificationService.createNotification(userId, title, message, type, referenceKey);
        } catch (Exception e) {
            log.warn("Could not persist notification for user {}: {}", userId, e.getMessage());
        }
    }

    // READ ALL (Students see own; ADMIN sees all)
    public List<EnrollmentResponse> getAllEnrollments() {
        if (!isCurrentUserAdmin() && isCurrentUserStudent()) {
            String currentUser = getCurrentUser();
            if (currentUser != null && !currentUser.isBlank()) {
                return enrollmentRepository.findByStudentId(currentUser).stream()
                        .map(this::convertToResponse)
                        .toList();
            }
        }
        return enrollmentRepository.findAll().stream()
                .map(this::convertToResponse)
                .toList();
    }

    /** Raw model list for the admin report endpoint (ADMIN-only). */
    public java.util.List<Enrollment> getAllEnrollmentsRaw() {
        return enrollmentRepository.findAllByOrderByCreatedAtDesc();
    }

    // READ BY ID
    public EnrollmentResponse getEnrollmentById(Long id) {
        Enrollment enrollment = enrollmentRepository.findById(id)
                .orElseThrow(() -> new EnrollmentNotFoundException("Enrollment not found with id: " + id));

        // Enforce ownership: Students can only view their own enrollments (ADMIN can view any)
        if (!isCurrentUserAdmin() && isCurrentUserStudent()) {
            String currentUser = getCurrentUser();
            if (currentUser != null && !enrollment.getStudentId().equalsIgnoreCase(currentUser)) {
                throw new AccessDeniedException("Students can only view their own enrollments");
            }
        }

        return convertToResponse(enrollment);
    }

    // READ BY STUDENT ID
    public List<EnrollmentResponse> getEnrollmentsByStudent(String studentId) {
        // Enforce ownership: Students can only view their own enrollments (ADMIN can view any)
        if (!isCurrentUserAdmin() && isCurrentUserStudent()) {
            String currentUser = getCurrentUser();
            if (currentUser != null && !currentUser.equalsIgnoreCase(studentId)) {
                throw new AccessDeniedException("Students can only view their own enrollments");
            }
        }

        return enrollmentRepository.findByStudentId(studentId).stream()
                .map(this::convertToResponse)
                .toList();
    }

    // CHECK ACCESS (for Course Service protected content)
    public boolean hasEnrolledAccess(Long courseId, String studentId) {
        if (courseId == null || studentId == null || studentId.isBlank()) {
            return false;
        }
        return enrollmentRepository.existsByStudentIdAndCourseIdAndStatusIn(
                studentId, courseId, List.of("ENROLLED", "COMPLETED"));
    }

    // UPDATE
    public EnrollmentResponse updateEnrollment(Long id, EnrollmentRequest request) {
        Enrollment enrollment = enrollmentRepository.findById(id)
                .orElseThrow(() -> new EnrollmentNotFoundException("Enrollment not found with id: " + id));

        if (request.getStudentId() != null && !request.getStudentId().isBlank()) {
            enrollment.setStudentId(request.getStudentId());
        }
        if (request.getCourseId() != null) {
            enrollment.setCourseId(request.getCourseId());
        }
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            enrollment.setStatus(request.getStatus().toUpperCase());
        }

        return convertToResponse(enrollmentRepository.save(enrollment));
    }

    // DELETE
    public void deleteEnrollment(Long id) {
        Enrollment enrollment = enrollmentRepository.findById(id)
                .orElseThrow(() -> new EnrollmentNotFoundException("Enrollment not found with id: " + id));
        compensateSeatReservation(enrollment, "Enrollment deleted by administrator");
        enrollmentRepository.delete(enrollment);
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

    private boolean isCurrentUserStudent() {
        if (isCurrentUserAdmin()) {
            return false;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_STUDENT") || a.getAuthority().equals("STUDENT"));
        }
        return false;
    }

    private EnrollmentResponse convertToResponse(Enrollment enrollment) {
        EnrollmentResponse response = new EnrollmentResponse();
        response.setId(enrollment.getId());
        response.setStudentId(enrollment.getStudentId());
        response.setCourseId(enrollment.getCourseId());
        response.setStatus(enrollment.getStatus());
        response.setSeatReserved(enrollment.isSeatReserved());
        response.setIdempotencyKey(enrollment.getIdempotencyKey());
        response.setFailureReason(enrollment.getFailureReason());
        response.setCreatedAt(enrollment.getCreatedAt());
        response.setUpdatedAt(enrollment.getUpdatedAt());
        return response;
    }
}