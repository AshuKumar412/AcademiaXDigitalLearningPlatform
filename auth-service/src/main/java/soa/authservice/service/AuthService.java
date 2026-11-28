package soa.authservice.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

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
import soa.authservice.exception.AccountStatusException;
import soa.authservice.exception.OtpRateLimitException;
import soa.authservice.exception.UserAlreadyExistsException;
import soa.authservice.model.AuthUser;
import soa.authservice.model.EmailOtp;
import soa.authservice.repository.AuthUserRepository;
import soa.authservice.repository.EmailOtpRepository;
import soa.authservice.security.JwtService;

@Service
public class AuthService {

    private static final int OTP_EXPIRY_MINUTES = 10;
    private static final int RESEND_COOLDOWN_SECONDS = 60;
    private static final int MAX_OTP_ATTEMPTS = 5;
    private static final String PURPOSE_REGISTRATION = "REGISTRATION";
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    @Value("${user.service.url:http://localhost:8082}")
    private String userServiceUrl = "http://localhost:8082";

    @Value("${internal.service.secret:AcademiaXInternalGatewaySecret2026}")
    private String internalSecret = "AcademiaXInternalGatewaySecret2026";

    private final AuthUserRepository authUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final EmailOtpRepository emailOtpRepository;
    private final OtpEmailService otpEmailService;

    public AuthService(AuthUserRepository authUserRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService) {
        this(authUserRepository, passwordEncoder, jwtService, null, null);
    }

    @Autowired
    public AuthService(AuthUserRepository authUserRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       EmailOtpRepository emailOtpRepository,
                       OtpEmailService otpEmailService) {
        this.authUserRepository = authUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.emailOtpRepository = emailOtpRepository;
        this.otpEmailService = otpEmailService;
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request) {

        if (request == null) {
            throw new IllegalArgumentException("Registration request cannot be null");
        }

        if (request.getUsername() == null || request.getUsername().trim().length() < 3) {
            throw new IllegalArgumentException("Username is required and must be at least 3 characters");
        }

        if (request.getPassword() == null || request.getPassword().length() < 6) {
            throw new IllegalArgumentException("Password is required and must be at least 6 characters");
        }

        String normalizedUsername = request.getUsername().trim().toLowerCase();

        if (authUserRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw new UserAlreadyExistsException("Username '" + request.getUsername().trim() + "' already exists");
        }

        String normalizedEmail = null;
        if (request.getEmail() != null && !request.getEmail().isBlank()) {
            normalizedEmail = request.getEmail().trim().toLowerCase();
            if (authUserRepository.existsByEmailIgnoreCase(normalizedEmail)) {
                throw new UserAlreadyExistsException("Email '" + request.getEmail().trim() + "' already exists");
            }
        }

        // Public registration must create STUDENT accounts only
        String role = "STUDENT";
        if (request.getRole() != null && !request.getRole().isBlank()) {
            String requestedRole = request.getRole().trim().toUpperCase();
            if (!requestedRole.equals("STUDENT")) {
                if (requestedRole.equals("INSTRUCTOR") || requestedRole.equals("ADMIN")) {
                    throw new IllegalArgumentException("Public registration is restricted to STUDENT accounts only. INSTRUCTOR and ADMIN accounts must be created through secure authorized operations.");
                } else {
                    throw new IllegalArgumentException("Role must be STUDENT, INSTRUCTOR, or ADMIN");
                }
            }
        }

        AuthUser user = new AuthUser();
        user.setUsername(normalizedUsername);
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(role);
        user.setEnabled(true);
        user.setAccountStatus("ACTIVE");

        AuthUser savedUser = authUserRepository.save(user);

        RegisterResponse response = new RegisterResponse();
        response.setSuccess(true);
        response.setMessage("Registration successful. Please log in to continue.");
        response.setUserId(savedUser.getUsername());
        response.setUsername(savedUser.getUsername());
        response.setRole(savedUser.getRole());

        return response;
    }

    @Transactional
    public OtpInitiationResponse registerStudent(StudentRegisterRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Registration request cannot be null");
        }
        validateRegistrationInputs(
                request.getFullName(), request.getEmail(), request.getPassword(), request.getConfirmPassword());

        String normalizedEmail = request.getEmail().trim().toLowerCase();
        if (authUserRepository.existsByEmailIgnoreCase(normalizedEmail)
                || authUserRepository.existsByUsernameIgnoreCase(normalizedEmail)) {
            throw new UserAlreadyExistsException("An account with email '" + normalizedEmail + "' already exists");
        }

        AuthUser user = new AuthUser();
        user.setUsername(normalizedEmail);
        user.setEmail(normalizedEmail);
        user.setFullName(request.getFullName().trim());
        user.setStudentId(request.getStudentId() != null && !request.getStudentId().isBlank()
                ? request.getStudentId().trim() : null);
        user.setDepartment(request.getDepartment() != null && !request.getDepartment().isBlank()
                ? request.getDepartment().trim() : null);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole("STUDENT");
        user.setEnabled(false);
        user.setAccountStatus("PENDING_VERIFICATION");

        authUserRepository.save(user);

        issueAndSendOtp(normalizedEmail, user.getFullName());

        OtpInitiationResponse response = new OtpInitiationResponse();
        response.setSuccess(true);
        response.setMessage("Verification code sent to " + OtpEmailService.maskEmail(normalizedEmail));
        response.setMaskedEmail(OtpEmailService.maskEmail(normalizedEmail));
        response.setRole("STUDENT");
        response.setAccountStatus("PENDING_VERIFICATION");
        response.setExpiresInSeconds(OTP_EXPIRY_MINUTES * 60);
        response.setResendCooldownSeconds(RESEND_COOLDOWN_SECONDS);
        return response;
    }

    @Transactional
    public OtpInitiationResponse registerInstructor(InstructorRegisterRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Registration request cannot be null");
        }
        validateRegistrationInputs(
                request.getFullName(), request.getEmail(), request.getPassword(), request.getConfirmPassword());

        String normalizedEmail = request.getEmail().trim().toLowerCase();
        if (authUserRepository.existsByEmailIgnoreCase(normalizedEmail)
                || authUserRepository.existsByUsernameIgnoreCase(normalizedEmail)) {
            throw new UserAlreadyExistsException("An account with email '" + normalizedEmail + "' already exists");
        }

        AuthUser user = new AuthUser();
        user.setUsername(normalizedEmail);
        user.setEmail(normalizedEmail);
        user.setFullName(request.getFullName().trim());
        user.setInstructorId(request.getInstructorId() != null && !request.getInstructorId().isBlank()
                ? request.getInstructorId().trim() : null);
        user.setDepartment(request.getDepartment() != null && !request.getDepartment().isBlank()
                ? request.getDepartment().trim() : null);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole("INSTRUCTOR");
        user.setEnabled(false);
        user.setAccountStatus("PENDING_VERIFICATION");

        authUserRepository.save(user);

        issueAndSendOtp(normalizedEmail, user.getFullName());

        OtpInitiationResponse response = new OtpInitiationResponse();
        response.setSuccess(true);
        response.setMessage("Verification code sent to " + OtpEmailService.maskEmail(normalizedEmail));
        response.setMaskedEmail(OtpEmailService.maskEmail(normalizedEmail));
        response.setRole("INSTRUCTOR");
        response.setAccountStatus("PENDING_VERIFICATION");
        response.setExpiresInSeconds(OTP_EXPIRY_MINUTES * 60);
        response.setResendCooldownSeconds(RESEND_COOLDOWN_SECONDS);
        return response;
    }

    @Transactional
    public RegisterResponse verifyOtp(VerifyOtpRequest request) {
        if (request == null || request.getEmail() == null || request.getEmail().isBlank()) {
            throw new IllegalArgumentException("Email is required");
        }
        if (request.getOtp() == null || !request.getOtp().trim().matches("^\\d{6}$")) {
            throw new IllegalArgumentException("A valid 6-digit verification code is required");
        }
        if (emailOtpRepository == null) {
            throw new IllegalStateException("OTP verification repository is not configured");
        }

        String normalizedEmail = request.getEmail().trim().toLowerCase();
        AuthUser user = authUserRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new IllegalArgumentException("No registration found for this email"));

        if ("ACTIVE".equalsIgnoreCase(user.getAccountStatus()) && user.isEnabled()) {
            throw new IllegalArgumentException("Account is already verified and active");
        }

        EmailOtp otpRecord = emailOtpRepository
                .findTopByEmailIgnoreCaseAndPurposeAndInvalidatedFalseOrderByCreatedAtDesc(
                        normalizedEmail, PURPOSE_REGISTRATION)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No active verification code found. Please request a new OTP."));

        if (otpRecord.getVerifiedAt() != null) {
            throw new IllegalArgumentException("This verification code has already been used.");
        }

        if (otpRecord.getExpiresAt().isBefore(LocalDateTime.now())) {
            otpRecord.setInvalidated(true);
            emailOtpRepository.save(otpRecord);
            throw new IllegalArgumentException("Verification code has expired. Please request a new OTP.");
        }

        if (otpRecord.getAttempts() >= MAX_OTP_ATTEMPTS) {
            otpRecord.setInvalidated(true);
            emailOtpRepository.save(otpRecord);
            throw new OtpRateLimitException(
                    "Maximum verification attempts exceeded. Please request a new OTP.");
        }

        String candidateHash = hashOtp(normalizedEmail, request.getOtp().trim());
        boolean matches = MessageDigest.isEqual(
                candidateHash.getBytes(StandardCharsets.UTF_8),
                otpRecord.getOtpHash().getBytes(StandardCharsets.UTF_8));

        if (!matches) {
            int nextAttempts = otpRecord.getAttempts() + 1;
            otpRecord.setAttempts(nextAttempts);
            if (nextAttempts >= MAX_OTP_ATTEMPTS) {
                otpRecord.setInvalidated(true);
            }
            emailOtpRepository.save(otpRecord);
            if (nextAttempts >= MAX_OTP_ATTEMPTS) {
                throw new OtpRateLimitException(
                        "Maximum verification attempts exceeded. Please request a new OTP.");
            }
            int remaining = MAX_OTP_ATTEMPTS - nextAttempts;
            throw new IllegalArgumentException(
                    "Incorrect verification code. " + remaining + " attempt(s) remaining.");
        }

        otpRecord.setVerifiedAt(LocalDateTime.now());
        otpRecord.setInvalidated(true);
        emailOtpRepository.save(otpRecord);

        if ("INSTRUCTOR".equalsIgnoreCase(user.getRole())) {
            user.setEnabled(false);
            user.setAccountStatus("PENDING_APPROVAL");
        } else {
            user.setEnabled(true);
            user.setAccountStatus("ACTIVE");
        }
        authUserRepository.save(user);

        if ("ACTIVE".equalsIgnoreCase(user.getAccountStatus())) {
            provisionUserProfile(user);
        }

        RegisterResponse response = new RegisterResponse();
        response.setSuccess(true);
        response.setUserId(user.getUsername());
        response.setUsername(user.getUsername());
        response.setRole(user.getRole());
        if ("INSTRUCTOR".equalsIgnoreCase(user.getRole())) {
            response.setMessage("Email verified. Your instructor account is pending administrator approval before login.");
        } else {
            response.setMessage("Email verified successfully. You may now sign in.");
        }
        return response;
    }

    @Transactional
    public OtpInitiationResponse resendOtp(ResendOtpRequest request) {
        if (request == null || request.getEmail() == null || request.getEmail().isBlank()) {
            throw new IllegalArgumentException("Email is required");
        }
        if (emailOtpRepository == null) {
            throw new IllegalStateException("OTP repository is not configured");
        }

        String normalizedEmail = request.getEmail().trim().toLowerCase();
        AuthUser user = authUserRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new IllegalArgumentException("No registration found for this email"));

        if (!"PENDING_VERIFICATION".equalsIgnoreCase(user.getAccountStatus())) {
            throw new IllegalArgumentException("Account email is already verified");
        }

        Optional<EmailOtp> lastOtpOpt = emailOtpRepository
                .findTopByEmailIgnoreCaseAndPurposeAndInvalidatedFalseOrderByCreatedAtDesc(
                        normalizedEmail, PURPOSE_REGISTRATION);
        if (lastOtpOpt.isPresent() && lastOtpOpt.get().getCreatedAt() != null) {
            long secondsElapsed = Duration.between(lastOtpOpt.get().getCreatedAt(), LocalDateTime.now()).getSeconds();
            if (secondsElapsed < RESEND_COOLDOWN_SECONDS) {
                long waitSeconds = RESEND_COOLDOWN_SECONDS - secondsElapsed;
                throw new OtpRateLimitException(
                        "Please wait " + waitSeconds + " second(s) before requesting a new code.");
            }
        }

        issueAndSendOtp(normalizedEmail, user.getFullName());

        OtpInitiationResponse response = new OtpInitiationResponse();
        response.setSuccess(true);
        response.setMessage("A new verification code has been sent to " + OtpEmailService.maskEmail(normalizedEmail));
        response.setMaskedEmail(OtpEmailService.maskEmail(normalizedEmail));
        response.setRole(user.getRole());
        response.setAccountStatus(user.getAccountStatus());
        response.setExpiresInSeconds(OTP_EXPIRY_MINUTES * 60);
        response.setResendCooldownSeconds(RESEND_COOLDOWN_SECONDS);
        return response;
    }

    public LoginResponse login(LoginRequest request) {

        if (request == null ||
            request.getUsername() == null || request.getUsername().isBlank() ||
            request.getPassword() == null || request.getPassword().isBlank()) {
            throw new IllegalArgumentException("Username and password are required");
        }

        String identifier = request.getUsername().trim().toLowerCase();

        Optional<AuthUser> userOpt = authUserRepository.findByUsernameIgnoreCase(identifier);
        if (userOpt.isEmpty()) {
            userOpt = authUserRepository.findByEmailIgnoreCase(identifier);
        }

        AuthUser user = userOpt.orElseThrow(() -> new BadCredentialsException("Invalid username or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BadCredentialsException("Invalid username or password");
        }

        String status = user.getAccountStatus() != null ? user.getAccountStatus().toUpperCase() : "ACTIVE";
        if ("PENDING_VERIFICATION".equals(status)) {
            throw new AccountStatusException(
                    "Email verification required. Please verify your 6-digit OTP before signing in.");
        }
        if ("PENDING_APPROVAL".equals(status)) {
            throw new AccountStatusException(
                    "Your instructor account is verified and awaiting administrator approval.");
        }
        if ("SUSPENDED".equals(status)) {
            throw new AccountStatusException("Account is suspended. Please contact an administrator.");
        }
        if ("REJECTED".equals(status) || !user.isEnabled()) {
            throw new AccountStatusException("Account is not active. Please contact an administrator.");
        }

        String token = jwtService.generateToken(
                user.getId(),
                user.getUsername(),
                user.getRole()
        );
        if (token == null) {
            token = jwtService.generateToken(user.getUsername(), user.getRole());
        }

        LoginResponse response = new LoginResponse();
        response.setToken(token);
        response.setUsername(user.getUsername());
        response.setRole(user.getRole());

        return response;
    }

    public List<PendingInstructorResponse> getPendingInstructors() {
        return authUserRepository.findByRoleAndAccountStatusOrderByIdDesc("INSTRUCTOR", "PENDING_APPROVAL")
                .stream()
                .map(this::toPendingInstructorResponse)
                .toList();
    }

    @Transactional
    public PendingInstructorResponse approveInstructor(Long id) {
        AuthUser user = authUserRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found with id: " + id));
        if (!"INSTRUCTOR".equalsIgnoreCase(user.getRole())) {
            throw new IllegalArgumentException("User is not an instructor");
        }
        if ("PENDING_VERIFICATION".equalsIgnoreCase(user.getAccountStatus())) {
            throw new IllegalArgumentException("Instructor must verify their email OTP before approval");
        }
        user.setEnabled(true);
        user.setAccountStatus("ACTIVE");
        AuthUser saved = authUserRepository.save(user);
        provisionUserProfile(saved);
        return toPendingInstructorResponse(saved);
    }

    private void provisionUserProfile(AuthUser user) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", user.getFullName() != null ? user.getFullName() : user.getUsername());
        body.put("email", user.getEmail() != null ? user.getEmail() : user.getUsername());
        body.put("role", user.getRole());
        body.put("department", user.getDepartment());
        body.put("studentId", user.getStudentId());
        body.put("instructorId", user.getInstructorId());

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(3000);
        requestFactory.setReadTimeout(5000);
        RestClient client = RestClient.builder().requestFactory(requestFactory).build();

        Exception lastError = null;
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                client.post()
                        .uri(userServiceUrl + "/users/internal/provision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Internal-Secret", internalSecret)
                        .body(body)
                        .retrieve()
                        .toBodilessEntity();
                user.setProfileProvisioned(true);
                authUserRepository.save(user);
                return;
            } catch (Exception ex) {
                lastError = ex;
                log.warn("Profile provisioning attempt {}/3 failed for {}: {}",
                        attempt, user.getUsername(), ex.getMessage());
            }
        }
        // Mark for outbox/scheduled repair — do not silently claim success
        user.setProfileProvisioned(false);
        authUserRepository.save(user);
        log.error("Profile provisioning failed after 3 attempts for {} (marked for repair): {}",
                user.getUsername(), lastError != null ? lastError.getMessage() : "unknown");
    }

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void retryPendingProfileProvisioning() {
        List<AuthUser> pending = authUserRepository.findByAccountStatusAndProfileProvisionedFalse("ACTIVE");
        for (AuthUser user : pending) {
            if ("ADMIN".equalsIgnoreCase(user.getRole())) {
                continue;
            }
            provisionUserProfile(user);
        }
    }

    @Transactional
    public PendingInstructorResponse rejectInstructor(Long id) {
        return rejectInstructor(id, null);
    }

    @Transactional
    public PendingInstructorResponse rejectInstructor(Long id, String reason) {
        AuthUser user = authUserRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found with id: " + id));
        if (!"INSTRUCTOR".equalsIgnoreCase(user.getRole())) {
            throw new IllegalArgumentException("User is not an instructor");
        }
        user.setEnabled(false);
        user.setAccountStatus("REJECTED");
        user.setRejectionReason(reason != null && !reason.isBlank() ? reason.trim() : "Rejected by administrator");
        return toPendingInstructorResponse(authUserRepository.save(user));
    }

    @Transactional
    public void suspendUser(Long id) {
        AuthUser user = authUserRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found with id: " + id));
        user.setEnabled(false);
        user.setAccountStatus("SUSPENDED");
        authUserRepository.save(user);
    }

    @Transactional
    public void activateUser(Long id) {
        AuthUser user = authUserRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found with id: " + id));
        user.setEnabled(true);
        user.setAccountStatus("ACTIVE");
        authUserRepository.save(user);
    }

    public boolean isUserActive(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return false;
        }
        String normalized = identifier.trim().toLowerCase();
        Optional<AuthUser> userOpt = authUserRepository.findByUsernameIgnoreCase(normalized);
        if (userOpt.isEmpty()) {
            userOpt = authUserRepository.findByEmailIgnoreCase(normalized);
        }
        if (userOpt.isEmpty()) {
            return false;
        }
        AuthUser user = userOpt.get();
        String status = user.getAccountStatus() != null ? user.getAccountStatus().toUpperCase() : "ACTIVE";
        return user.isEnabled() && "ACTIVE".equals(status);
    }

    private void validateRegistrationInputs(String fullName, String email, String password, String confirmPassword) {
        if (fullName == null || fullName.trim().length() < 2) {
            throw new IllegalArgumentException("Full name is required (minimum 2 characters)");
        }
        if (email == null || !EMAIL_PATTERN.matcher(email.trim()).matches()) {
            throw new IllegalArgumentException("A valid email address is required");
        }
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters");
        }
        if (confirmPassword == null || !password.equals(confirmPassword)) {
            throw new IllegalArgumentException("Password and confirm password do not match");
        }
    }

    private void issueAndSendOtp(String normalizedEmail, String fullName) {
        if (emailOtpRepository == null || otpEmailService == null) {
            throw new IllegalStateException("Email OTP subsystem is not configured");
        }

        // Invalidate any previous active OTPs for this email
        List<EmailOtp> activeOtps = emailOtpRepository
                .findByEmailIgnoreCaseAndPurposeAndInvalidatedFalseAndVerifiedAtIsNull(
                        normalizedEmail, PURPOSE_REGISTRATION);
        for (EmailOtp old : activeOtps) {
            old.setInvalidated(true);
        }
        if (!activeOtps.isEmpty()) {
            emailOtpRepository.saveAll(activeOtps);
        }

        String rawOtp = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));

        EmailOtp otpEntity = new EmailOtp();
        otpEntity.setEmail(normalizedEmail);
        otpEntity.setOtpHash(hashOtp(normalizedEmail, rawOtp));
        otpEntity.setPurpose(PURPOSE_REGISTRATION);
        otpEntity.setExpiresAt(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES));
        otpEntity.setAttempts(0);
        otpEntity.setInvalidated(false);
        emailOtpRepository.save(otpEntity);

        otpEmailService.sendOtpEmail(normalizedEmail, fullName, rawOtp);
    }

    private String hashOtp(String email, String otp) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest((email.toLowerCase() + ":" + otp).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 hashing unavailable", e);
        }
    }

    private PendingInstructorResponse toPendingInstructorResponse(AuthUser u) {
        PendingInstructorResponse res = new PendingInstructorResponse();
        res.setId(u.getId());
        res.setUsername(u.getUsername());
        res.setFullName(u.getFullName());
        res.setEmail(u.getEmail());
        res.setInstructorId(u.getInstructorId());
        res.setDepartment(u.getDepartment());
        res.setAccountStatus(u.getAccountStatus());
        return res;
    }
}
