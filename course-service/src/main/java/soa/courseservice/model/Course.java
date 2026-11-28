package soa.courseservice.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "courses")
public class Course {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;
    private String instructor;   // instructor name (display)
    private String instructorId; // instructor userId from User Service
    private int capacity;

    @Column(name = "enrolled_count", nullable = false)
    private int enrolledCount = 0;

    @Column(name = "status", nullable = false)
    private String status = "OPEN"; // OPEN or CLOSED

    @Column(name = "enrollment_deadline")
    private LocalDateTime enrollmentDeadline;

    private String category;

    @Column(precision = 10, scale = 2, nullable = false, columnDefinition = "numeric(10,2) default 0")
    private BigDecimal price = BigDecimal.ZERO;

    @Column(columnDefinition = "TEXT")
    private String description;

    private String thumbnail;

    @Column(name = "approval_status", nullable = false, columnDefinition = "varchar(32) default 'PUBLISHED'")
    private String approvalStatus = "PUBLISHED"; // DRAFT, SUBMITTED, PUBLISHED, REJECTED

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "featured_flag", nullable = false, columnDefinition = "boolean default false")
    private boolean featuredFlag = false;

    @Column(columnDefinition = "TEXT")
    private String syllabus;

    private String duration;

    @Column(name = "average_rating", nullable = false, columnDefinition = "double precision default 0")
    private double averageRating = 0.0;

    @Column(name = "review_count", nullable = false, columnDefinition = "integer default 0")
    private int reviewCount = 0;

    public Long getId() { 
        return id; 
    }
    public void setId(Long id) { 
        this.id = id; 
    }

    public String getTitle() { 
        return title; 
    }
    public void setTitle(String title) { 
        this.title = title; 
    }

    public String getInstructor() { 
        return instructor; 
    }
    public void setInstructor(String instructor) { 
        this.instructor = instructor; 
    }

    public String getInstructorId() { 
        return instructorId; 
    }
    public void setInstructorId(String instructorId) { 
        this.instructorId = instructorId; 
    }

    public int getCapacity() { 
        return capacity; 
    }
    public void setCapacity(int capacity) { 
        this.capacity = capacity; 
    }

    public int getEnrolledCount() {
        return enrolledCount;
    }
    public void setEnrolledCount(int enrolledCount) {
        this.enrolledCount = enrolledCount;
    }

    public String getStatus() {
        return status;
    }
    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getEnrollmentDeadline() {
        return enrollmentDeadline;
    }
    public void setEnrollmentDeadline(LocalDateTime enrollmentDeadline) {
        this.enrollmentDeadline = enrollmentDeadline;
    }

    public String getCategory() {
        return category;
    }
    public void setCategory(String category) {
        this.category = category;
    }

    public java.math.BigDecimal getPrice() {
        return price == null ? java.math.BigDecimal.ZERO : price;
    }
    public void setPrice(java.math.BigDecimal price) {
        this.price = price == null ? java.math.BigDecimal.ZERO : price;
    }

    public String getDescription() {
        return description;
    }
    public void setDescription(String description) {
        this.description = description;
    }

    public String getThumbnail() {
        return thumbnail;
    }
    public void setThumbnail(String thumbnail) {
        this.thumbnail = thumbnail;
    }

    public String getApprovalStatus() {
        return approvalStatus == null ? "PUBLISHED" : approvalStatus;
    }
    public void setApprovalStatus(String approvalStatus) {
        this.approvalStatus = approvalStatus;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }
    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

    public boolean isFeaturedFlag() {
        return featuredFlag;
    }
    public void setFeaturedFlag(boolean featuredFlag) {
        this.featuredFlag = featuredFlag;
    }

    public String getSyllabus() {
        return syllabus;
    }
    public void setSyllabus(String syllabus) {
        this.syllabus = syllabus;
    }

    public String getDuration() {
        return duration;
    }
    public void setDuration(String duration) {
        this.duration = duration;
    }

    public double getAverageRating() {
        return averageRating;
    }
    public void setAverageRating(double averageRating) {
        this.averageRating = averageRating;
    }

    public int getReviewCount() {
        return reviewCount;
    }
    public void setReviewCount(int reviewCount) {
        this.reviewCount = reviewCount;
    }
}