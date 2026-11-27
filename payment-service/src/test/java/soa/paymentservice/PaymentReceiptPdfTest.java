package soa.paymentservice;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import soa.paymentservice.client.CourseClient;
import soa.paymentservice.client.EnrollmentClient;
import soa.paymentservice.client.UserClient;
import soa.paymentservice.dto.EnrollmentClientResponse;
import soa.paymentservice.exception.InvalidReceiptRequestException;
import soa.paymentservice.exception.PaymentNotFoundException;
import soa.paymentservice.model.Payment;
import soa.paymentservice.repository.PaymentRepository;
import soa.paymentservice.service.PaymentService;

class PaymentReceiptPdfTest {

    private PaymentRepository paymentRepository;
    private EnrollmentClient enrollmentClient;
    private CourseClient courseClient;
    private UserClient userClient;
    private PaymentService paymentService;

    @BeforeEach
    void setup() {
        paymentRepository = Mockito.mock(PaymentRepository.class);
        enrollmentClient = Mockito.mock(EnrollmentClient.class);
        courseClient = Mockito.mock(CourseClient.class);
        userClient = Mockito.mock(UserClient.class);
        paymentService = new PaymentService(paymentRepository, enrollmentClient, courseClient, userClient);
        setAuth("student1", "STUDENT");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void setAuth(String username, String role) {
        var auth = new UsernamePasswordAuthenticationToken(
                username, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private Payment buildPayment(Long id, String status) {
        Payment p = new Payment();
        p.setId(id);
        p.setEnrollmentId(10L);
        p.setAmount(new BigDecimal("500.00"));
        p.setPaymentStatus(status);
        p.setPaymentMethod("CARD");
        p.setTransactionId("TXN-123456");
        p.setCreatedAt(LocalDateTime.now());
        return p;
    }

    @Test
    void successfulPayment_generatesValidPdfReceipt() {
        Payment p = buildPayment(1L, "SUCCESS");
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(p));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        EnrollmentClientResponse enr = new EnrollmentClientResponse();
        enr.setId(10L);
        enr.setStudentId("student1");
        enr.setCourseId(2L);
        when(enrollmentClient.getEnrollmentById(10L)).thenReturn(enr);
        when(courseClient.getCourseById(2L)).thenReturn(Map.of("title", "Distributed Systems"));
        when(userClient.getUserById("student1")).thenReturn(Map.of("name", "Ashu Kumar"));

        PaymentService.ReceiptDownload receipt = paymentService.generateReceiptPdf(1L);

        assertNotNull(receipt.receiptNumber());
        assertTrue(receipt.receiptNumber().startsWith("RCP-1-"));
        assertNotNull(receipt.content());
        assertTrue(receipt.content().length > 500);
        // Verify PDF magic header "%PDF"
        assertEquals("%PDF", new String(receipt.content(), 0, 4));
    }

    @Test
    void failedPayment_rejectsReceiptGeneration() {
        Payment p = buildPayment(2L, "FAILED");
        when(paymentRepository.findById(2L)).thenReturn(Optional.of(p));

        EnrollmentClientResponse enr = new EnrollmentClientResponse();
        enr.setId(10L);
        enr.setStudentId("student1");
        when(enrollmentClient.getEnrollmentById(10L)).thenReturn(enr);

        assertThrows(InvalidReceiptRequestException.class, () -> paymentService.generateReceiptPdf(2L));
    }

    @Test
    void pendingPayment_rejectsReceiptGeneration() {
        Payment p = buildPayment(3L, "PENDING");
        when(paymentRepository.findById(3L)).thenReturn(Optional.of(p));

        EnrollmentClientResponse enr = new EnrollmentClientResponse();
        enr.setId(10L);
        enr.setStudentId("student1");
        when(enrollmentClient.getEnrollmentById(10L)).thenReturn(enr);

        assertThrows(InvalidReceiptRequestException.class, () -> paymentService.generateReceiptPdf(3L));
    }

    @Test
    void invalidPaymentId_throwsNotFound() {
        when(paymentRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(PaymentNotFoundException.class, () -> paymentService.generateReceiptPdf(999L));
    }

    @Test
    void unauthorizedStudent_cannotDownloadOtherStudentsReceipt() {
        setAuth("other_student", "STUDENT");
        Payment p = buildPayment(1L, "SUCCESS");
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(p));

        EnrollmentClientResponse enr = new EnrollmentClientResponse();
        enr.setId(10L);
        enr.setStudentId("student1");
        when(enrollmentClient.getEnrollmentById(10L)).thenReturn(enr);

        assertThrows(AccessDeniedException.class, () -> paymentService.generateReceiptPdf(1L));
    }
}
