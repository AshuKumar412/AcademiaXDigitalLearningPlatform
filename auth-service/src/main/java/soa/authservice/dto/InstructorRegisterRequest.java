package soa.authservice.dto;

public class InstructorRegisterRequest {
    private String fullName;
    private String email;
    private String password;
    private String confirmPassword;
    private String instructorId;
    private String department;

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getConfirmPassword() { return confirmPassword; }
    public void setConfirmPassword(String confirmPassword) { this.confirmPassword = confirmPassword; }

    public String getInstructorId() { return instructorId; }
    public void setInstructorId(String instructorId) { this.instructorId = instructorId; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
}
