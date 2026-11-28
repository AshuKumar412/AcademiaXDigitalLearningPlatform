package soa.authservice.controller;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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

    @Value("${internal.service.secret:AcademiaXInternalGatewaySecret2026}")
    private String internalSecret;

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
    public PendingInstructorResponse rejectInstructor(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : null;
        return authService.rejectInstructor(id, reason);
    }

    @PostMapping("/admin/users/{id}/suspend")
    public ResponseEntity<Map<String, Object>> suspendUser(@PathVariable Long id) {
        authService.suspendUser(id);
        return ResponseEntity.ok(Map.of("success", true, "status", "SUSPENDED"));
    }

    @PostMapping("/admin/users/{id}/activate")
    public ResponseEntity<Map<String, Object>> activateUser(@PathVariable Long id) {
        authService.activateUser(id);
        return ResponseEntity.ok(Map.of("success", true, "status", "ACTIVE"));
    }

    @GetMapping("/internal/active")
    public ResponseEntity<Map<String, Boolean>> isUserActive(
            @RequestParam String username,
            @RequestHeader(value = "X-Internal-Secret", required = false) String secretHeader) {
        if (internalSecret == null || !internalSecret.equals(secretHeader)) {
            throw new AccessDeniedException("Invalid internal service secret");
        }
        return ResponseEntity.ok(Map.of("active", authService.isUserActive(username)));
    }
}
