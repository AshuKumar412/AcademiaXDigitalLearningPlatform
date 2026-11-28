package soa.enrollmentservice.dto;

import java.time.LocalDateTime;

public class WaitlistResponse {
    private Long id;
    private Long courseId;
    private String studentId;
    private Integer position;
    private String status;
    private LocalDateTime createdAt;
    private Long promotedEnrollmentId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCourseId() { return courseId; }
    public void setCourseId(Long courseId) { this.courseId = courseId; }
    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }
    public Integer getPosition() { return position; }
    public void setPosition(Integer position) { this.position = position; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getPromotedEnrollmentId() { return promotedEnrollmentId; }
    public void setPromotedEnrollmentId(Long promotedEnrollmentId) { this.promotedEnrollmentId = promotedEnrollmentId; }
}
