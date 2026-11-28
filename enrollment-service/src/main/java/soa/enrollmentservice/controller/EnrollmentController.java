package soa.enrollmentservice.controller;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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

import soa.enrollmentservice.dto.AdminEnrollmentReport;
import soa.enrollmentservice.dto.EnrollmentRequest;
import soa.enrollmentservice.dto.EnrollmentResponse;
import soa.enrollmentservice.dto.StudentDashboardResponse;
import soa.enrollmentservice.service.CertificateService;
import soa.enrollmentservice.service.EnrollmentService;

@RestController
@RequestMapping("/enrollments")
public class EnrollmentController {

    private final EnrollmentService enrollmentService;
    private final CertificateService certificateService;

    public EnrollmentController(EnrollmentService enrollmentService, CertificateService certificateService) {
        this.enrollmentService = enrollmentService;
        this.certificateService = certificateService;
    }

    // CREATE (SAGA ORCHESTRATION)
    @PostMapping
    public EnrollmentResponse createEnrollment(@RequestBody EnrollmentRequest request) {
        return enrollmentService.createEnrollment(request);
    }

    // STUDENT DASHBOARD AGGREGATION
    @GetMapping("/dashboard")
    public StudentDashboardResponse getStudentDashboard() {
        return enrollmentService.getStudentDashboard();
    }

    // READ ALL
    @GetMapping
    public List<EnrollmentResponse> getAllEnrollments() {
        return enrollmentService.getAllEnrollments();
    }

    // READ BY ID
    @GetMapping("/{id}")
    public EnrollmentResponse getEnrollmentById(@PathVariable Long id) {
        return enrollmentService.getEnrollmentById(id);
    }

    // READ BY STUDENT ID
    @GetMapping("/by-student/{studentId}")
    public List<EnrollmentResponse> getEnrollmentsByStudent(@PathVariable String studentId) {
        return enrollmentService.getEnrollmentsByStudent(studentId);
    }

    // CHECK PROTECTED CONTENT ACCESS
    @GetMapping("/check-access")
    public ResponseEntity<Boolean> checkAccess(
            @RequestParam Long courseId,
            @RequestParam String studentId) {
        return ResponseEntity.ok(enrollmentService.hasEnrolledAccess(courseId, studentId));
    }

    // SAGA RECONCILIATION ENDPOINT
    @PostMapping("/{id}/reconcile")
    public EnrollmentResponse reconcileEnrollment(@PathVariable Long id) {
        return enrollmentService.reconcileEnrollment(id);
    }

    // SAGA CANCELLATION & COMPENSATION ENDPOINT
    @PostMapping("/{id}/cancel")
    public EnrollmentResponse cancelEnrollment(
            @PathVariable Long id,
            @RequestParam(defaultValue = "Cancelled by user or administrator") String reason) {
        return enrollmentService.cancelEnrollment(id, reason);
    }

    // CONFIRM PAYMENT ENDPOINT (notified by Payment Service)
    @PostMapping("/{id}/confirm-payment")
    public EnrollmentResponse confirmPayment(
            @PathVariable Long id,
            @RequestParam(defaultValue = "SUCCESS") String paymentStatus) {
        return enrollmentService.confirmPayment(id, paymentStatus);
    }

    // EXISTS CHECK (used by Payment Service via Feign)
    @GetMapping("/{id}/exists")
    public ResponseEntity<Boolean> existsById(@PathVariable Long id) {
        try {
            enrollmentService.getEnrollmentById(id);
            return ResponseEntity.ok(true);
        } catch (Exception e) {
            return ResponseEntity.ok(false);
        }
    }

    // CERTIFICATE DOWNLOAD (Phase 18) – requires COMPLETED enrollment; student gets own, admin gets any
    @GetMapping("/{id}/certificate")
    public ResponseEntity<byte[]> downloadCertificate(@PathVariable Long id) {
        byte[] cert = certificateService.generateCertificate(id);
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_PLAIN)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"certificate-enrollment-" + id + ".txt\"")
                .body(cert);
    }

    // ADMIN ENROLLMENT REPORT (Phase 19)
    @GetMapping("/admin/report")
    public ResponseEntity<?> getAdminReport(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "false") boolean exportCsv) {

        var allEnrollments = enrollmentService.getAllEnrollmentsRaw();

        var filtered = (status != null && !status.isBlank())
                ? allEnrollments.stream().filter(e -> status.equalsIgnoreCase(e.getStatus())).toList()
                : allEnrollments;

        AdminEnrollmentReport report = new AdminEnrollmentReport();
        report.setTotalEnrollments(filtered.size());
        report.setEnrolledCount(filtered.stream().filter(e -> "ENROLLED".equalsIgnoreCase(e.getStatus())).count());
        report.setCompletedCount(filtered.stream().filter(e -> "COMPLETED".equalsIgnoreCase(e.getStatus())).count());
        report.setCancelledCount(filtered.stream().filter(e -> "CANCELLED".equalsIgnoreCase(e.getStatus())).count());
        report.setPendingPaymentCount(filtered.stream().filter(e -> "PENDING_PAYMENT".equalsIgnoreCase(e.getStatus())).count());

        var rows = filtered.stream().map(e -> {
            AdminEnrollmentReport.EnrollmentRow row = new AdminEnrollmentReport.EnrollmentRow();
            row.setEnrollmentId(e.getId());
            row.setStudentId(e.getStudentId());
            row.setCourseId(e.getCourseId());
            row.setStatus(e.getStatus());
            row.setCreatedAt(e.getCreatedAt());
            row.setUpdatedAt(e.getUpdatedAt());
            return row;
        }).toList();
        report.setRows(rows);

        if (exportCsv) {
            StringBuilder csv = new StringBuilder("enrollmentId,studentId,courseId,status,createdAt,updatedAt\n");
            for (var row : rows) {
                csv.append(row.getEnrollmentId()).append(",")
                   .append(row.getStudentId()).append(",")
                   .append(row.getCourseId()).append(",")
                   .append(row.getStatus()).append(",")
                   .append(row.getCreatedAt()).append(",")
                   .append(row.getUpdatedAt()).append("\n");
            }
            byte[] csvBytes = csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            return ResponseEntity.ok()
                    .contentType(org.springframework.http.MediaType.parseMediaType("text/csv"))
                    .header("Content-Disposition", "attachment; filename=\"enrollments-report.csv\"")
                    .body(csvBytes);
        }

        return ResponseEntity.ok(report);
    }

    // UPDATE
    @PutMapping("/{id}")
    public EnrollmentResponse updateEnrollment(
            @PathVariable Long id,
            @RequestBody EnrollmentRequest request) {
        return enrollmentService.updateEnrollment(id, request);
    }

    // DELETE
    @DeleteMapping("/{id}")
    public String deleteEnrollment(@PathVariable Long id) {
        enrollmentService.deleteEnrollment(id);
        return "Enrollment deleted successfully";
    }
}