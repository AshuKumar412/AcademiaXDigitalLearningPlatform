package soa.courseservice.dto;

import java.math.BigDecimal;
import java.util.List;

public class InstructorAnalyticsResponse {

    private String instructorId;
    private int totalCourses;
    private int publishedCourses;
    private int totalEnrolledStudents;
    private int totalCapacity;
    private BigDecimal totalRevenue = BigDecimal.ZERO;
    private int verifiedPurchases;
    private double averageRating;
    private int totalReviews;
    private List<CourseMetric> courses;

    public static class CourseMetric {
        private Long courseId;
        private String title;
        private String approvalStatus;
        private int enrolledCount;
        private int capacity;
        private double averageRating;
        private int reviewCount;
        private BigDecimal revenue = BigDecimal.ZERO;

        public Long getCourseId() { return courseId; }
        public void setCourseId(Long courseId) { this.courseId = courseId; }

        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }

        public String getApprovalStatus() { return approvalStatus; }
        public void setApprovalStatus(String approvalStatus) { this.approvalStatus = approvalStatus; }

        public int getEnrolledCount() { return enrolledCount; }
        public void setEnrolledCount(int enrolledCount) { this.enrolledCount = enrolledCount; }

        public int getCapacity() { return capacity; }
        public void setCapacity(int capacity) { this.capacity = capacity; }

        public double getAverageRating() { return averageRating; }
        public void setAverageRating(double averageRating) { this.averageRating = averageRating; }

        public int getReviewCount() { return reviewCount; }
        public void setReviewCount(int reviewCount) { this.reviewCount = reviewCount; }

        public BigDecimal getRevenue() { return revenue; }
        public void setRevenue(BigDecimal revenue) { this.revenue = revenue; }
    }

    public String getInstructorId() { return instructorId; }
    public void setInstructorId(String instructorId) { this.instructorId = instructorId; }

    public int getTotalCourses() { return totalCourses; }
    public void setTotalCourses(int totalCourses) { this.totalCourses = totalCourses; }

    public int getPublishedCourses() { return publishedCourses; }
    public void setPublishedCourses(int publishedCourses) { this.publishedCourses = publishedCourses; }

    public int getTotalEnrolledStudents() { return totalEnrolledStudents; }
    public void setTotalEnrolledStudents(int totalEnrolledStudents) { this.totalEnrolledStudents = totalEnrolledStudents; }

    public int getTotalCapacity() { return totalCapacity; }
    public void setTotalCapacity(int totalCapacity) { this.totalCapacity = totalCapacity; }

    public BigDecimal getTotalRevenue() { return totalRevenue; }
    public void setTotalRevenue(BigDecimal totalRevenue) { this.totalRevenue = totalRevenue; }

    public int getVerifiedPurchases() { return verifiedPurchases; }
    public void setVerifiedPurchases(int verifiedPurchases) { this.verifiedPurchases = verifiedPurchases; }

    public double getAverageRating() { return averageRating; }
    public void setAverageRating(double averageRating) { this.averageRating = averageRating; }

    public int getTotalReviews() { return totalReviews; }
    public void setTotalReviews(int totalReviews) { this.totalReviews = totalReviews; }

    public List<CourseMetric> getCourses() { return courses; }
    public void setCourses(List<CourseMetric> courses) { this.courses = courses; }
}
