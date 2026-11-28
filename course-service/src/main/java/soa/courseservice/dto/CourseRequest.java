package soa.courseservice.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class CourseRequest {

    private String title;
    private String instructor;   // display name
    private String instructorId; // userId of instructor (validated against User Service)
    private int capacity;
    private String status = "OPEN";
    private LocalDateTime enrollmentDeadline;
    private String category;
    private BigDecimal price;
    private String description;
    private String thumbnail;
    private String approvalStatus;
    private Boolean featuredFlag;
    private String syllabus;
    private String duration;

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getInstructor() { return instructor; }
    public void setInstructor(String instructor) { this.instructor = instructor; }

    public String getInstructorId() { return instructorId; }
    public void setInstructorId(String instructorId) { this.instructorId = instructorId; }

    public int getCapacity() { return capacity; }
    public void setCapacity(int capacity) { this.capacity = capacity; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getEnrollmentDeadline() { return enrollmentDeadline; }
    public void setEnrollmentDeadline(LocalDateTime enrollmentDeadline) { this.enrollmentDeadline = enrollmentDeadline; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getThumbnail() { return thumbnail; }
    public void setThumbnail(String thumbnail) { this.thumbnail = thumbnail; }

    public String getApprovalStatus() { return approvalStatus; }
    public void setApprovalStatus(String approvalStatus) { this.approvalStatus = approvalStatus; }

    public Boolean getFeaturedFlag() { return featuredFlag; }
    public void setFeaturedFlag(Boolean featuredFlag) { this.featuredFlag = featuredFlag; }

    public String getSyllabus() { return syllabus; }
    public void setSyllabus(String syllabus) { this.syllabus = syllabus; }

    public String getDuration() { return duration; }
    public void setDuration(String duration) { this.duration = duration; }
}