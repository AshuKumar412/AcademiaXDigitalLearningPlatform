package soa.authservice.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import soa.authservice.dto.InstructorRegisterRequest;
import soa.authservice.dto.LoginRequest;
import soa.authservice.dto.LoginResponse;
import soa.authservice.dto.OtpInitiationResponse;
import soa.authservice.dto.PendingInstructorResponse;
import soa.authservice.dto.RegisterRequest;
import soa.authservice.dto.RegisterResponse;
import soa.authservice.dto.ResendOtpRequest;
import soa.authservice.dto.StudentRegisterRequest;
import soa.authservice.dto.VerifyOtpRequest;
import soa.authservice.service.AuthService;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public RegisterResponse register(@RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/register/student")
    public OtpInitiationResponse registerStudent(@RequestBody StudentRegisterRequest request) {
        return authService.registerStudent(request);
    }

    @PostMapping("/register/instructor")
    public OtpInitiationResponse registerInstructor(@RequestBody InstructorRegisterRequest request) {
        return authService.registerInstructor(request);
    }

    @PostMapping("/verify-otp")
    public RegisterResponse verifyOtp(@RequestBody VerifyOtpRequest request) {
        return authService.verifyOtp(request);
    }

    @PostMapping("/resend-otp")
    public OtpInitiationResponse resendOtp(@RequestBody ResendOtpRequest request) {
        return authService.resendOtp(request);
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/admin/pending-instructors")
    public List<PendingInstructorResponse> getPendingInstructors() {
        return authService.getPendingInstructors();
    }

    @PostMapping("/admin/instructors/{id}/approve")
    public PendingInstructorResponse approveInstructor(@PathVariable Long id) {
        return authService.approveInstructor(id);
    }

    @PostMapping("/admin/instructors/{id}/reject")
    public PendingInstructorResponse rejectInstructor(@PathVariable Long id) {
        return authService.rejectInstructor(id);
    }
}
