package soa.paymentservice;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import soa.paymentservice.client.EnrollmentClient;
import soa.paymentservice.dto.EnrollmentClientResponse;
import soa.paymentservice.dto.PaymentProofRequest;
import soa.paymentservice.dto.PurchaseRequest;
import soa.paymentservice.dto.PurchaseResponse;
import soa.paymentservice.model.Purchase;
import soa.paymentservice.repository.PurchaseRepository;
import soa.paymentservice.service.PurchaseService;

class PurchaseServiceTest {

    private PurchaseRepository purchaseRepository;
    private EnrollmentClient enrollmentClient;
    private PurchaseService purchaseService;

    @BeforeEach
    void setUp() {
        purchaseRepository = mock(PurchaseRepository.class);
        enrollmentClient = mock(EnrollmentClient.class);
        purchaseService = new PurchaseService(purchaseRepository, enrollmentClient);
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
    void testCreatePurchase_ManualUpiCalculatesGstAndTotal() {
        authenticateAs("student_alice", "STUDENT");

        EnrollmentClientResponse enrollment = new EnrollmentClientResponse();
        enrollment.setId(101L);
        enrollment.setStudentId("student_alice");
        enrollment.setCourseId(3L);
        enrollment.setStatus("PENDING_PAYMENT");
        when(enrollmentClient.getEnrollmentById(101L)).thenReturn(enrollment);
        when(purchaseRepository.findByEnrollmentId(101L)).thenReturn(Optional.empty());
        when(purchaseRepository.save(any(Purchase.class))).thenAnswer(inv -> {
            Purchase p = inv.getArgument(0);
            p.setId(1L);
            return p;
        });

        PurchaseRequest req = new PurchaseRequest();
        req.setEnrollmentId(101L);
        req.setCourseId(3L);
        req.setAmount(new BigDecimal("1000.00"));

        PurchaseResponse resp = purchaseService.createPurchase(req);
        assertEquals("MANUAL_UPI", resp.getPaymentMode());
        assertEquals("PENDING_PAYMENT", resp.getStatus());
        assertEquals(new BigDecimal("180.00"), resp.getGstAmount());
        assertEquals(new BigDecimal("1180.00"), resp.getTotalAmount());
        assertFalse(resp.isRazorpayEnabled());
    }

    @Test
    void testCreatePurchase_RazorpayBlockedWhenDisabled() {
        authenticateAs("student_alice", "STUDENT");

        EnrollmentClientResponse enrollment = new EnrollmentClientResponse();
        enrollment.setId(101L);
        enrollment.setStudentId("student_alice");
        enrollment.setCourseId(3L);
        enrollment.setStatus("PENDING_PAYMENT");
        when(enrollmentClient.getEnrollmentById(101L)).thenReturn(enrollment);

        PurchaseRequest req = new PurchaseRequest();
        req.setEnrollmentId(101L);
        req.setAmount(new BigDecimal("1000.00"));
        req.setPaymentMode("RAZORPAY");

        assertThrows(IllegalStateException.class, () -> purchaseService.createPurchase(req));
        verify(purchaseRepository, never()).save(any());
    }

    @Test
    void testSubmitProof_UniqueUtrSucceedsAndDuplicateRejected() {
        authenticateAs("student_alice", "STUDENT");

        Purchase p = new Purchase();
        p.setId(10L);
        p.setEnrollmentId(101L);
        p.setStudentId("student_alice");
        p.setCourseId(3L);
        p.setAmount(new BigDecimal("1000.00"));
        p.setGstAmount(new BigDecimal("180.00"));
        p.setTotalAmount(new BigDecimal("1180.00"));
        p.setStatus("PENDING_PAYMENT");

        when(purchaseRepository.findById(10L)).thenReturn(Optional.of(p));
        when(purchaseRepository.existsByUtrNumber("UTR123456789")).thenReturn(false);
        when(purchaseRepository.save(any(Purchase.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentProofRequest proof = new PaymentProofRequest();
        proof.setUtrNumber("utr123456789");
        proof.setPaymentProofUrl("https://proofs.example/utr.png");

        PurchaseResponse resp = purchaseService.submitProof(10L, proof);
        assertEquals("PROOF_SUBMITTED", resp.getStatus());
        assertEquals("UTR123456789", resp.getUtrNumber());

        // Now test duplicate UTR on another purchase
        Purchase p2 = new Purchase();
        p2.setId(11L);
        p2.setStudentId("student_alice");
        p2.setStatus("PENDING_PAYMENT");
        when(purchaseRepository.findById(11L)).thenReturn(Optional.of(p2));
        when(purchaseRepository.existsByUtrNumber("UTR123456789")).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> purchaseService.submitProof(11L, proof));
    }

    @Test
    void testAdminVerifyAndRefundFlow() {
        authenticateAs("admin", "ADMIN");

        Purchase p = new Purchase();
        p.setId(10L);
        p.setEnrollmentId(101L);
        p.setStudentId("student_alice");
        p.setCourseId(3L);
        p.setStatus("PROOF_SUBMITTED");

        when(purchaseRepository.findById(10L)).thenReturn(Optional.of(p));
        when(purchaseRepository.save(any(Purchase.class))).thenAnswer(inv -> inv.getArgument(0));

        PurchaseResponse verified = purchaseService.verifyPurchase(10L);
        assertEquals("VERIFIED", verified.getStatus());
        assertEquals("admin", verified.getVerifiedBy());
        verify(enrollmentClient).confirmPayment(101L, "SUCCESS");

        PurchaseResponse refunded = purchaseService.refundPurchase(10L, "Duplicate payment");
        assertEquals("REFUNDED", refunded.getStatus());
        assertEquals("Duplicate payment", refunded.getRefundReason());
    }

    @Test
    void testAdminRejectPurchase_NotifiesEnrollmentFailed() {
        authenticateAs("admin", "ADMIN");

        Purchase p = new Purchase();
        p.setId(12L);
        p.setEnrollmentId(102L);
        p.setStudentId("student_alice");
        p.setCourseId(3L);
        p.setStatus("PROOF_SUBMITTED");

        when(purchaseRepository.findById(12L)).thenReturn(Optional.of(p));
        when(purchaseRepository.save(any(Purchase.class))).thenAnswer(inv -> inv.getArgument(0));

        PurchaseResponse rejected = purchaseService.rejectPurchase(12L, "Invalid UTR");
        assertEquals("FAILED", rejected.getStatus());
        assertEquals("Invalid UTR", rejected.getRejectionReason());
        verify(enrollmentClient).confirmPayment(102L, "FAILED");
    }
}
