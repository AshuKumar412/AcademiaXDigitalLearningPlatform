package soa.enrollmentservice.dto;

import java.time.LocalDateTime;
import java.util.List;

public class AdminEnrollmentReport {

    private long totalEnrollments;
    private long enrolledCount;
    private long completedCount;
    private long cancelledCount;
    private long pendingPaymentCount;
    private List<EnrollmentRow> rows;

    public static class EnrollmentRow {
        private Long enrollmentId;
        private String studentId;
        private Long courseId;
        private String status;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;

        public Long getEnrollmentId() { return enrollmentId; }
        public void setEnrollmentId(Long enrollmentId) { this.enrollmentId = enrollmentId; }

        public String getStudentId() { return studentId; }
        public void setStudentId(String studentId) { this.studentId = studentId; }

        public Long getCourseId() { return courseId; }
        public void setCourseId(Long courseId) { this.courseId = courseId; }

        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }

        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

        public LocalDateTime getUpdatedAt() { return updatedAt; }
        public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    }

    public long getTotalEnrollments() { return totalEnrollments; }
    public void setTotalEnrollments(long totalEnrollments) { this.totalEnrollments = totalEnrollments; }

    public long getEnrolledCount() { return enrolledCount; }
    public void setEnrolledCount(long enrolledCount) { this.enrolledCount = enrolledCount; }

    public long getCompletedCount() { return completedCount; }
    public void setCompletedCount(long completedCount) { this.completedCount = completedCount; }

    public long getCancelledCount() { return cancelledCount; }
    public void setCancelledCount(long cancelledCount) { this.cancelledCount = cancelledCount; }

    public long getPendingPaymentCount() { return pendingPaymentCount; }
    public void setPendingPaymentCount(long pendingPaymentCount) { this.pendingPaymentCount = pendingPaymentCount; }

    public List<EnrollmentRow> getRows() { return rows; }
    public void setRows(List<EnrollmentRow> rows) { this.rows = rows; }
}
