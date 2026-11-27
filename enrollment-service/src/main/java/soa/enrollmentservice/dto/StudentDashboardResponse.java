package soa.enrollmentservice.dto;

import java.time.LocalDateTime;
import java.util.List;

public class StudentDashboardResponse {

    private String studentId;
    private int totalEnrolledCourses;
    private int activeEnrollments;
    private int completedCourses;
    private int pendingPayments;
    private List<DashboardCourseItem> courses;
    private List<DashboardActivityItem> recentActivity;

    public static class DashboardCourseItem {
        private Long enrollmentId;
        private Long courseId;
        private String courseTitle;
        private String instructor;
        private String status;
        private boolean seatReserved;
        private LocalDateTime enrollmentDate;

        public Long getEnrollmentId() { return enrollmentId; }
        public void setEnrollmentId(Long enrollmentId) { this.enrollmentId = enrollmentId; }

        public Long getCourseId() { return courseId; }
        public void setCourseId(Long courseId) { this.courseId = courseId; }

        public String getCourseTitle() { return courseTitle; }
        public void setCourseTitle(String courseTitle) { this.courseTitle = courseTitle; }

        public String getInstructor() { return instructor; }
        public void setInstructor(String instructor) { this.instructor = instructor; }

        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }

        public boolean isSeatReserved() { return seatReserved; }
        public void setSeatReserved(boolean seatReserved) { this.seatReserved = seatReserved; }

        public LocalDateTime getEnrollmentDate() { return enrollmentDate; }
        public void setEnrollmentDate(LocalDateTime enrollmentDate) { this.enrollmentDate = enrollmentDate; }
    }

    public static class DashboardActivityItem {
        private Long enrollmentId;
        private Long courseId;
        private String courseTitle;
        private String status;
        private String message;
        private LocalDateTime timestamp;

        public Long getEnrollmentId() { return enrollmentId; }
        public void setEnrollmentId(Long enrollmentId) { this.enrollmentId = enrollmentId; }

        public Long getCourseId() { return courseId; }
        public void setCourseId(Long courseId) { this.courseId = courseId; }

        public String getCourseTitle() { return courseTitle; }
        public void setCourseTitle(String courseTitle) { this.courseTitle = courseTitle; }

        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }

        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }

        public LocalDateTime getTimestamp() { return timestamp; }
        public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
    }

    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }

    public int getTotalEnrolledCourses() { return totalEnrolledCourses; }
    public void setTotalEnrolledCourses(int totalEnrolledCourses) { this.totalEnrolledCourses = totalEnrolledCourses; }

    public int getActiveEnrollments() { return activeEnrollments; }
    public void setActiveEnrollments(int activeEnrollments) { this.activeEnrollments = activeEnrollments; }

    public int getCompletedCourses() { return completedCourses; }
    public void setCompletedCourses(int completedCourses) { this.completedCourses = completedCourses; }

    public int getPendingPayments() { return pendingPayments; }
    public void setPendingPayments(int pendingPayments) { this.pendingPayments = pendingPayments; }

    public List<DashboardCourseItem> getCourses() { return courses; }
    public void setCourses(List<DashboardCourseItem> courses) { this.courses = courses; }

    public List<DashboardActivityItem> getRecentActivity() { return recentActivity; }
    public void setRecentActivity(List<DashboardActivityItem> recentActivity) { this.recentActivity = recentActivity; }
}
