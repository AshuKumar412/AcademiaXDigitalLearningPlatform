package soa.paymentservice.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import soa.paymentservice.client.CourseClient;
import soa.paymentservice.client.EnrollmentClient;
import soa.paymentservice.dto.EnrollmentClientResponse;
import soa.paymentservice.dto.PaymentProofRequest;
import soa.paymentservice.dto.PurchaseRequest;
import soa.paymentservice.dto.PurchaseResponse;
import soa.paymentservice.exception.PaymentNotFoundException;
import soa.paymentservice.model.Purchase;
import soa.paymentservice.repository.PurchaseRepository;

@Service
public class PurchaseService {

    private static final Logger log = LoggerFactory.getLogger(PurchaseService.class);

    private final PurchaseRepository purchaseRepository;
    private final EnrollmentClient enrollmentClient;
    private final CourseClient courseClient;

    @Value("${academiax.payment.razorpay.enabled:false}")
    private boolean razorpayEnabled = false;

    @Value("${academiax.payment.manual-upi.id:academiax@upi}")
    private String manualUpiId = "academiax@upi";

    @Value("${academiax.payment.manual-upi.payee:AcademiaX Education}")
    private String manualUpiPayee = "AcademiaX Education";

    @Value("${academiax.tax.rate:0.18}")
    private BigDecimal taxRate = new BigDecimal("0.18");

    public PurchaseService(PurchaseRepository purchaseRepository, EnrollmentClient enrollmentClient) {
        this(purchaseRepository, enrollmentClient, null);
    }

    @Autowired
    public PurchaseService(PurchaseRepository purchaseRepository,
                           EnrollmentClient enrollmentClient,
                           CourseClient courseClient) {
        this.purchaseRepository = purchaseRepository;
        this.enrollmentClient = enrollmentClient;
        this.courseClient = courseClient;
    }

    /**
     * Create a new purchase for an enrollment (default MANUAL_UPI; RAZORPAY behind config flag).
     */
    @Transactional
    public PurchaseResponse createPurchase(PurchaseRequest request) {
        if (request.getEnrollmentId() == null) {
            throw new IllegalArgumentException("enrollmentId is required");
        }

        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<Purchase> existingByKey = purchaseRepository.findByIdempotencyKey(request.getIdempotencyKey());
            if (existingByKey.isPresent()) {
                return convertToResponse(existingByKey.get());
            }
        }

        EnrollmentClientResponse enrollment = enrollmentClient.getEnrollmentById(request.getEnrollmentId());
        if (enrollment == null) {
            throw new IllegalArgumentException("Enrollment not found: " + request.getEnrollmentId());
        }

        String currentUser = resolveCurrentUser();
        if (!isCurrentUserAdmin() && enrollment.getStudentId() != null
                && !isOwnedByCurrentUser(enrollment.getStudentId())) {
            throw new AccessDeniedException("Students can only create purchases for their own enrollments");
        }

        if ("ENROLLED".equalsIgnoreCase(enrollment.getStatus()) || "COMPLETED".equalsIgnoreCase(enrollment.getStatus())) {
            throw new IllegalStateException("Enrollment is already completed");
        }
        if ("CANCELLED".equalsIgnoreCase(enrollment.getStatus())) {
            throw new IllegalStateException("Cannot purchase a cancelled enrollment");
        }

        String mode = request.getPaymentMode() != null && !request.getPaymentMode().isBlank()
                ? request.getPaymentMode().trim().toUpperCase()
                : "MANUAL_UPI";
        if ("RAZORPAY".equals(mode) && !razorpayEnabled) {
            throw new IllegalStateException("Razorpay payment gateway is disabled. Please use MANUAL_UPI.");
        }
        if (!"MANUAL_UPI".equals(mode) && !"RAZORPAY".equals(mode)) {
            throw new IllegalArgumentException("Unsupported payment mode: " + mode);
        }

        Optional<Purchase> existingByEnrollment = purchaseRepository.findByEnrollmentId(request.getEnrollmentId());
        if (existingByEnrollment.isPresent()) {
            Purchase existing = existingByEnrollment.get();
            if (!"FAILED".equalsIgnoreCase(existing.getStatus()) && !"REFUNDED".equalsIgnoreCase(existing.getStatus())) {
                return convertToResponse(existing);
            }
        }

        Long resolvedCourseId = enrollment.getCourseId() != null ? enrollment.getCourseId() : request.getCourseId();
        BigDecimal baseAmount = resolveAuthoritativeCoursePrice(resolvedCourseId, request.getAmount());
        if (baseAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Amount cannot be negative");
        }
        BigDecimal effectiveRate = taxRate != null ? taxRate : BigDecimal.ZERO;
        BigDecimal gstAmount = baseAmount.multiply(effectiveRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = baseAmount.add(gstAmount).setScale(2, RoundingMode.HALF_UP);

        Purchase purchase = new Purchase();
        purchase.setEnrollmentId(request.getEnrollmentId());
        purchase.setStudentId(enrollment.getStudentId() != null ? enrollment.getStudentId() : currentUser);
        purchase.setCourseId(resolvedCourseId);
        purchase.setAmount(baseAmount.setScale(2, RoundingMode.HALF_UP));
        purchase.setGstAmount(gstAmount);
        purchase.setTotalAmount(totalAmount);
        purchase.setPaymentMode(mode);
        purchase.setStatus("PENDING_PAYMENT");
        purchase.setIdempotencyKey(request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()
                ? request.getIdempotencyKey()
                : "PUR-" + UUID.randomUUID());

        return convertToResponse(purchaseRepository.save(purchase));
    }

    /**
     * Student submits UPI transaction reference (unique UTR) and optional proof URL.
     */
    @Transactional
    public PurchaseResponse submitProof(Long purchaseId, PaymentProofRequest proofRequest) {
        Purchase purchase = purchaseRepository.findById(purchaseId)
                .orElseThrow(() -> new PaymentNotFoundException("Purchase not found: " + purchaseId));

        if (!isCurrentUserAdmin() && !isOwnedByCurrentUser(purchase.getStudentId())) {
            throw new AccessDeniedException("Students can only submit payment proof for their own purchases");
        }

        if (!"PENDING_PAYMENT".equalsIgnoreCase(purchase.getStatus())) {
            throw new IllegalStateException("Payment proof can only be submitted for PENDING_PAYMENT purchases");
        }

        String utr = proofRequest.getUtrNumber() != null ? proofRequest.getUtrNumber().trim().toUpperCase() : "";
        if (utr.isBlank() || utr.length() < 6) {
            throw new IllegalArgumentException("Valid UTR / transaction reference number (min 6 chars) is required");
        }
        if (purchaseRepository.existsByUtrNumber(utr)) {
            throw new IllegalStateException("This UTR number has already been submitted for another purchase");
        }

        purchase.setUtrNumber(utr);
        purchase.setPaymentProofUrl(proofRequest.getPaymentProofUrl());
        purchase.setSubmittedAt(LocalDateTime.now());
        purchase.setStatus("PROOF_SUBMITTED");
        purchase.setRejectionReason(null);

        return convertToResponse(purchaseRepository.save(purchase));
    }

    /**
     * Admin queue of purchases awaiting manual payment verification.
     */
    public List<PurchaseResponse> getPendingVerificationQueue() {
        return purchaseRepository.findByStatusOrderBySubmittedAtAsc("PROOF_SUBMITTED")
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    /**
     * Admin verifies a submitted payment proof -> auto-enrolls the student.
     */
    @Transactional
    public PurchaseResponse verifyPurchase(Long purchaseId) {
        Purchase purchase = purchaseRepository.findById(purchaseId)
                .orElseThrow(() -> new PaymentNotFoundException("Purchase not found: " + purchaseId));

        if (!"PROOF_SUBMITTED".equalsIgnoreCase(purchase.getStatus())
                && !"PENDING_PAYMENT".equalsIgnoreCase(purchase.getStatus())) {
            throw new IllegalStateException("Purchase is not awaiting verification (status: " + purchase.getStatus() + ")");
        }

        purchase.setStatus("VERIFIED");
        purchase.setVerifiedAt(LocalDateTime.now());
        purchase.setVerifiedBy(resolveCurrentUser());
        purchase.setRejectionReason(null);
        Purchase saved = purchaseRepository.save(purchase);

        try {
            enrollmentClient.confirmPayment(purchase.getEnrollmentId(), "SUCCESS");
        } catch (Exception e) {
            log.error("Failed to notify enrollment-service for verified purchase {}: {}", purchaseId, e.getMessage());
            throw new RuntimeException("Purchase verified, but enrollment confirmation failed: " + e.getMessage());
        }

        return convertToResponse(saved);
    }

    /**
     * Admin rejects a submitted payment proof -> marks purchase FAILED and releases seat.
     */
    @Transactional
    public PurchaseResponse rejectPurchase(Long purchaseId, String reason) {
        Purchase purchase = purchaseRepository.findById(purchaseId)
                .orElseThrow(() -> new PaymentNotFoundException("Purchase not found: " + purchaseId));

        if ("VERIFIED".equalsIgnoreCase(purchase.getStatus()) || "REFUNDED".equalsIgnoreCase(purchase.getStatus())) {
            throw new IllegalStateException("Cannot reject a " + purchase.getStatus() + " purchase");
        }

        purchase.setStatus("FAILED");
        purchase.setVerifiedAt(LocalDateTime.now());
        purchase.setVerifiedBy(resolveCurrentUser());
        purchase.setRejectionReason(reason != null && !reason.isBlank() ? reason : "Payment proof rejected by admin");
        Purchase saved = purchaseRepository.save(purchase);

        try {
            enrollmentClient.confirmPayment(purchase.getEnrollmentId(), "FAILED");
        } catch (Exception e) {
            log.warn("Could not notify enrollment-service of rejected purchase {}: {}", purchaseId, e.getMessage());
        }

        return convertToResponse(saved);
    }

    /**
     * Admin marks a verified purchase as manually refunded.
     */
    @Transactional
    public PurchaseResponse refundPurchase(Long purchaseId, String reason) {
        Purchase purchase = purchaseRepository.findById(purchaseId)
                .orElseThrow(() -> new PaymentNotFoundException("Purchase not found: " + purchaseId));

        if (!"VERIFIED".equalsIgnoreCase(purchase.getStatus())) {
            throw new IllegalStateException("Only VERIFIED purchases can be refunded");
        }

        purchase.setStatus("REFUNDED");
        purchase.setRefundReason(reason != null && !reason.isBlank() ? reason : "Manual refund processed by admin");
        purchase.setRefundedAt(LocalDateTime.now());
        return convertToResponse(purchaseRepository.save(purchase));
    }

    public List<PurchaseResponse> getMyPurchases() {
        String currentUser = resolveCurrentUser();
        return purchaseRepository.findByStudentIdOrderByCreatedAtDesc(currentUser)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    public PurchaseResponse getPurchaseById(Long id) {
        Purchase purchase = purchaseRepository.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException("Purchase not found: " + id));
        if (!isCurrentUserAdmin() && !isOwnedByCurrentUser(purchase.getStudentId())) {
            throw new AccessDeniedException("Students can only view their own purchases");
        }
        return convertToResponse(purchase);
    }

    public Map<String, Object> getRevenueByCourses(List<Long> courseIds) {
        Map<String, Object> result = new HashMap<>();
        if (courseIds == null || courseIds.isEmpty()) {
            result.put("totalRevenue", BigDecimal.ZERO);
            result.put("verifiedPurchases", 0);
            result.put("revenueByCourse", Map.of());
            return result;
        }
        List<Purchase> verified = purchaseRepository.findByCourseIdInAndStatus(courseIds, "VERIFIED");
        BigDecimal totalRevenue = BigDecimal.ZERO;
        Map<Long, BigDecimal> byCourse = new HashMap<>();
        for (Purchase p : verified) {
            BigDecimal amt = p.getTotalAmount() != null ? p.getTotalAmount() : BigDecimal.ZERO;
            totalRevenue = totalRevenue.add(amt);
            byCourse.merge(p.getCourseId(), amt, BigDecimal::add);
        }
        result.put("totalRevenue", totalRevenue);
        result.put("verifiedPurchases", verified.size());
        result.put("revenueByCourse", byCourse);
        return result;
    }

    private BigDecimal resolveAuthoritativeCoursePrice(Long courseId, BigDecimal fallbackAmount) {
        if (courseClient != null && courseId != null) {
            Map<String, Object> course = courseClient.getCourseById(courseId);
            if (course != null && course.get("price") != null) {
                return new BigDecimal(course.get("price").toString());
            }
        }
        return fallbackAmount != null ? fallbackAmount : BigDecimal.ZERO;
    }

    private boolean isOwnedByCurrentUser(String ownerStudentId) {
        if (ownerStudentId == null) {
            return false;
        }
        String currentUser = resolveCurrentUser();
        if (ownerStudentId.equalsIgnoreCase(currentUser)) {
            return true;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getDetails() instanceof io.jsonwebtoken.Claims claims) {
            String claimUserId = claims.get("userId", String.class);
            Object claimId = claims.get("id");
            if (claimUserId != null && ownerStudentId.equalsIgnoreCase(claimUserId)) {
                return true;
            }
            if (claimId != null && ownerStudentId.equalsIgnoreCase(String.valueOf(claimId))) {
                return true;
            }
        }
        return false;
    }

    private String resolveCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            throw new AccessDeniedException("Authentication required");
        }
        return auth.getName();
    }

    private boolean isCurrentUserAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return false;
        }
        return auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()) || "ADMIN".equals(a.getAuthority()));
    }

    private PurchaseResponse convertToResponse(Purchase p) {
        PurchaseResponse resp = new PurchaseResponse();
        resp.setId(p.getId());
        resp.setEnrollmentId(p.getEnrollmentId());
        resp.setStudentId(p.getStudentId());
        resp.setCourseId(p.getCourseId());
        resp.setAmount(p.getAmount());
        resp.setGstAmount(p.getGstAmount());
        resp.setTotalAmount(p.getTotalAmount());
        resp.setPaymentMode(p.getPaymentMode());
        resp.setStatus(p.getStatus());
        resp.setUtrNumber(p.getUtrNumber());
        resp.setPaymentProofUrl(p.getPaymentProofUrl());
        resp.setSubmittedAt(p.getSubmittedAt());
        resp.setVerifiedAt(p.getVerifiedAt());
        resp.setVerifiedBy(p.getVerifiedBy());
        resp.setRejectionReason(p.getRejectionReason());
        resp.setRefundReason(p.getRefundReason());
        resp.setRefundedAt(p.getRefundedAt());
        resp.setIdempotencyKey(p.getIdempotencyKey());
        resp.setCreatedAt(p.getCreatedAt());
        resp.setUpiId(manualUpiId);
        resp.setUpiPayeeName(manualUpiPayee);
        resp.setRazorpayEnabled(razorpayEnabled);
        return resp;
    }
}
