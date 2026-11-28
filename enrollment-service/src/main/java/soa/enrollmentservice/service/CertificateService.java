package soa.enrollmentservice.service;

import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import soa.enrollmentservice.exception.EnrollmentNotFoundException;
import soa.enrollmentservice.model.Enrollment;
import soa.enrollmentservice.repository.EnrollmentRepository;

@Service
public class CertificateService {

    private final EnrollmentRepository enrollmentRepository;

    public CertificateService(EnrollmentRepository enrollmentRepository) {
        this.enrollmentRepository = enrollmentRepository;
    }

    /**
     * Generates a plain-text certificate for a COMPLETED enrollment.
     * Only the enrolled student or an ADMIN may request the certificate.
     *
     * @param enrollmentId the enrollment ID
     * @return UTF-8 bytes of the certificate text
     */
    public byte[] generateCertificate(Long enrollmentId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new EnrollmentNotFoundException("Enrollment not found: " + enrollmentId));

        if (!"COMPLETED".equalsIgnoreCase(enrollment.getStatus())) {
            throw new IllegalStateException(
                    "Certificate is only available for COMPLETED enrollments. Current status: " + enrollment.getStatus());
        }

        String currentUser = getCurrentUser();
        boolean isAdmin = isCurrentUserAdmin();

        if (!isAdmin && (currentUser == null || !currentUser.equalsIgnoreCase(enrollment.getStudentId()))) {
            throw new AccessDeniedException("You can only download your own certificate");
        }

        String completedOn = enrollment.getUpdatedAt() != null
                ? enrollment.getUpdatedAt().format(DateTimeFormatter.ofPattern("dd MMMM yyyy"))
                : LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd MMMM yyyy"));

        String certificate = buildCertificateText(enrollment.getStudentId(), enrollment.getCourseId(), completedOn, enrollmentId);
        return certificate.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    private String buildCertificateText(String studentId, Long courseId, String completedOn, Long enrollmentId) {
        return """
                ╔══════════════════════════════════════════════════════════════════╗
                ║               AcademiaX – Certificate of Completion              ║
                ║            Your Future. Your Courses. Your Success.              ║
                ╚══════════════════════════════════════════════════════════════════╝
                
                This is to certify that
                
                    Student ID : %s
                
                has successfully completed the course with
                
                    Course ID  : %s
                    Enrollment : %s
                
                Completed on : %s
                
                Issued by AcademiaX Digital Learning Platform
                ════════════════════════════════════════════════════════════════════
                
                NOTE: This certificate may be verified by contacting support@academiax.in
                """.formatted(studentId, courseId, enrollmentId, completedOn);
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
        if (auth != null && auth.isAuthenticated()) {
            return auth.getAuthorities().stream()
                    .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()) || "ADMIN".equals(a.getAuthority()));
        }
        return false;
    }
}
