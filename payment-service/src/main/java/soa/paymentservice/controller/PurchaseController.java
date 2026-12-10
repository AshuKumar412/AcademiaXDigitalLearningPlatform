package soa.paymentservice.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import soa.paymentservice.dto.PaymentProofRequest;
import soa.paymentservice.dto.PurchaseRequest;
import soa.paymentservice.dto.PurchaseResponse;
import soa.paymentservice.dto.PurchaseVerificationRequest;
import soa.paymentservice.service.PurchaseService;

@RestController
public class PurchaseController {

    private final PurchaseService purchaseService;

    public PurchaseController(PurchaseService purchaseService) {
        this.purchaseService = purchaseService;
    }

    @PostMapping("/purchases")
    public ResponseEntity<PurchaseResponse> createPurchase(@RequestBody PurchaseRequest request) {
        return ResponseEntity.ok(purchaseService.createPurchase(request));
    }

    @GetMapping("/purchases/my")
    public ResponseEntity<List<PurchaseResponse>> getMyPurchases() {
        return ResponseEntity.ok(purchaseService.getMyPurchases());
    }

    @GetMapping("/purchases/{id}")
    public ResponseEntity<PurchaseResponse> getPurchaseById(@PathVariable Long id) {
        return ResponseEntity.ok(purchaseService.getPurchaseById(id));
    }

    @PutMapping("/purchases/{id}/proof")
    public ResponseEntity<PurchaseResponse> submitProof(
            @PathVariable Long id,
            @RequestBody PaymentProofRequest request) {
        return ResponseEntity.ok(purchaseService.submitProof(id, request));
    }

    @GetMapping("/payments/admin/pending-verification")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<PurchaseResponse>> getPendingVerificationQueue() {
        return ResponseEntity.ok(purchaseService.getPendingVerificationQueue());
    }

    @GetMapping("/purchases/internal/revenue-by-courses")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR', 'INTERNAL_SERVICE')")
    public ResponseEntity<java.util.Map<String, Object>> getRevenueByCourses(
            @org.springframework.web.bind.annotation.RequestParam(required = false) List<Long> courseIds) {
        return ResponseEntity.ok(purchaseService.getRevenueByCourses(courseIds));
    }

    @PostMapping("/purchases/{id}/verify")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PurchaseResponse> verifyPurchase(@PathVariable Long id) {
        return ResponseEntity.ok(purchaseService.verifyPurchase(id));
    }

    @PostMapping("/purchases/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PurchaseResponse> rejectPurchase(
            @PathVariable Long id,
            @RequestBody(required = false) PurchaseVerificationRequest request) {
        String reason = request != null ? request.getReason() : null;
        return ResponseEntity.ok(purchaseService.rejectPurchase(id, reason));
    }

    @PostMapping("/purchases/{id}/refund")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PurchaseResponse> refundPurchase(
            @PathVariable Long id,
            @RequestBody(required = false) PurchaseVerificationRequest request) {
        String reason = request != null ? request.getReason() : null;
        return ResponseEntity.ok(purchaseService.refundPurchase(id, reason));
    }
}
