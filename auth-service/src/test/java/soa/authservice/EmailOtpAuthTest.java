package soa.authservice;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import soa.authservice.dto.InstructorRegisterRequest;
import soa.authservice.dto.LoginRequest;
import soa.authservice.dto.LoginResponse;
import soa.authservice.dto.OtpInitiationResponse;
import soa.authservice.dto.RegisterResponse;
import soa.authservice.dto.ResendOtpRequest;
import soa.authservice.dto.StudentRegisterRequest;
import soa.authservice.dto.VerifyOtpRequest;
import soa.authservice.exception.AccountStatusException;
import soa.authservice.exception.EmailDeliveryException;
import soa.authservice.exception.OtpRateLimitException;
import soa.authservice.exception.UserAlreadyExistsException;
import soa.authservice.model.AuthUser;
import soa.authservice.model.EmailOtp;
import soa.authservice.repository.AuthUserRepository;
import soa.authservice.repository.EmailOtpRepository;
import soa.authservice.security.JwtService;
import soa.authservice.service.AuthService;
import soa.authservice.service.OtpEmailService;

class EmailOtpAuthTest {

    private AuthUserRepository authUserRepository;
    private EmailOtpRepository emailOtpRepository;
    private OtpEmailService otpEmailService;
    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setup() {
        authUserRepository = Mockito.mock(AuthUserRepository.class);
        emailOtpRepository = Mockito.mock(EmailOtpRepository.class);
        otpEmailService = Mockito.mock(OtpEmailService.class);
        passwordEncoder = new BCryptPasswordEncoder();
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secret", "AcademiaXSecretKeyForJWTAuthentication2026");
        ReflectionTestUtils.setField(jwtService, "jwtExpirationMs", 604800000L);
        authService = new AuthService(
                authUserRepository, passwordEncoder, jwtService, emailOtpRepository, otpEmailService);
    }

    private String hashOtp(String email, String otp) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest((email.toLowerCase() + ":" + otp).getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : hash) hex.append(String.format("%02x", b));
        return hex.toString();
    }

    @Test
    void studentRegistration_createsPendingUser_sendsOtp_andNeverExposesOtp() {
        when(authUserRepository.existsByEmailIgnoreCase("alice@uni.edu")).thenReturn(false);
        when(authUserRepository.existsByUsernameIgnoreCase("alice@uni.edu")).thenReturn(false);
        when(emailOtpRepository.findByEmailIgnoreCaseAndPurposeAndInvalidatedFalseAndVerifiedAtIsNull(anyString(), anyString()))
                .thenReturn(List.of());

        StudentRegisterRequest req = new StudentRegisterRequest();
        req.setFullName("Alice Student");
        req.setEmail("alice@uni.edu");
        req.setPassword("secret123");
        req.setConfirmPassword("secret123");
        req.setStudentId("STU100");
        req.setDepartment("CSE");

        OtpInitiationResponse res = authService.registerStudent(req);

        assertTrue(res.isSuccess());
        assertEquals("STUDENT", res.getRole());
        assertEquals("PENDING_VERIFICATION", res.getAccountStatus());
        assertFalse(res.getMessage().matches(".*\\b\\d{6}\\b.*"));

        ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(otpEmailService, times(1)).sendOtpEmail(eq("alice@uni.edu"), eq("Alice Student"), otpCaptor.capture());
        assertTrue(otpCaptor.getValue().matches("^\\d{6}$"));
    }

    @Test
    void duplicateEmailRegistration_rejected() {
        when(authUserRepository.existsByEmailIgnoreCase("dup@uni.edu")).thenReturn(true);

        StudentRegisterRequest req = new StudentRegisterRequest();
        req.setFullName("Dup User");
        req.setEmail("dup@uni.edu");
        req.setPassword("secret123");
        req.setConfirmPassword("secret123");

        assertThrows(UserAlreadyExistsException.class, () -> authService.registerStudent(req));
    }

    @Test
    void correctOtpVerification_activatesStudent_andAllowsLogin() throws Exception {
        AuthUser user = new AuthUser();
        user.setId(1L);
        user.setUsername("alice@uni.edu");
        user.setEmail("alice@uni.edu");
        user.setPassword(passwordEncoder.encode("secret123"));
        user.setRole("STUDENT");
        user.setEnabled(false);
        user.setAccountStatus("PENDING_VERIFICATION");

        EmailOtp otp = new EmailOtp();
        otp.setEmail("alice@uni.edu");
        otp.setOtpHash(hashOtp("alice@uni.edu", "482910"));
        otp.setExpiresAt(LocalDateTime.now().plusMinutes(4));

        when(authUserRepository.findByEmailIgnoreCase("alice@uni.edu")).thenReturn(Optional.of(user));
        when(emailOtpRepository.findTopByEmailIgnoreCaseAndPurposeAndInvalidatedFalseOrderByCreatedAtDesc("alice@uni.edu", "REGISTRATION"))
                .thenReturn(Optional.of(otp));

        VerifyOtpRequest verifyReq = new VerifyOtpRequest();
        verifyReq.setEmail("alice@uni.edu");
        verifyReq.setOtp("482910");

        RegisterResponse verifyRes = authService.verifyOtp(verifyReq);
        assertTrue(verifyRes.isSuccess());
        assertTrue(user.isEnabled());
        assertEquals("ACTIVE", user.getAccountStatus());

        when(authUserRepository.findByUsernameIgnoreCase("alice@uni.edu")).thenReturn(Optional.of(user));
        LoginRequest loginReq = new LoginRequest();
        loginReq.setUsername("alice@uni.edu");
        loginReq.setPassword("secret123");
        LoginResponse loginRes = authService.login(loginReq);
        assertNotNull(loginRes.getToken());
    }

    @Test
    void instructorVerification_setsPendingApproval_blocksLoginUntilAdminApproves() throws Exception {
        AuthUser instructor = new AuthUser();
        instructor.setId(2L);
        instructor.setUsername("prof@uni.edu");
        instructor.setEmail("prof@uni.edu");
        instructor.setPassword(passwordEncoder.encode("profpass1"));
        instructor.setRole("INSTRUCTOR");
        instructor.setEnabled(false);
        instructor.setAccountStatus("PENDING_VERIFICATION");

        EmailOtp otp = new EmailOtp();
        otp.setEmail("prof@uni.edu");
        otp.setOtpHash(hashOtp("prof@uni.edu", "123456"));
        otp.setExpiresAt(LocalDateTime.now().plusMinutes(4));

        when(authUserRepository.findByEmailIgnoreCase("prof@uni.edu")).thenReturn(Optional.of(instructor));
        when(emailOtpRepository.findTopByEmailIgnoreCaseAndPurposeAndInvalidatedFalseOrderByCreatedAtDesc("prof@uni.edu", "REGISTRATION"))
                .thenReturn(Optional.of(otp));

        VerifyOtpRequest verifyReq = new VerifyOtpRequest();
        verifyReq.setEmail("prof@uni.edu");
        verifyReq.setOtp("123456");
        authService.verifyOtp(verifyReq);

        assertFalse(instructor.isEnabled());
        assertEquals("PENDING_APPROVAL", instructor.getAccountStatus());

        when(authUserRepository.findByUsernameIgnoreCase("prof@uni.edu")).thenReturn(Optional.of(instructor));
        LoginRequest loginReq = new LoginRequest();
        loginReq.setUsername("prof@uni.edu");
        loginReq.setPassword("profpass1");
        assertThrows(AccountStatusException.class, () -> authService.login(loginReq));

        // Admin approves instructor
        when(authUserRepository.findById(2L)).thenReturn(Optional.of(instructor));
        when(authUserRepository.save(any(AuthUser.class))).thenAnswer(inv -> inv.getArgument(0));
        authService.approveInstructor(2L);
        assertTrue(instructor.isEnabled());
        assertEquals("ACTIVE", instructor.getAccountStatus());
    }

    @Test
    void expiredOtp_andIncorrectOtp_andMaxAttempts_andReusedOtp_rejected() throws Exception {
        AuthUser user = new AuthUser();
        user.setEmail("bob@uni.edu");
        user.setRole("STUDENT");
        user.setEnabled(false);
        user.setAccountStatus("PENDING_VERIFICATION");
        when(authUserRepository.findByEmailIgnoreCase("bob@uni.edu")).thenReturn(Optional.of(user));

        // Expired
        EmailOtp expired = new EmailOtp();
        expired.setEmail("bob@uni.edu");
        expired.setOtpHash(hashOtp("bob@uni.edu", "111111"));
        expired.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        when(emailOtpRepository.findTopByEmailIgnoreCaseAndPurposeAndInvalidatedFalseOrderByCreatedAtDesc("bob@uni.edu", "REGISTRATION"))
                .thenReturn(Optional.of(expired));

        VerifyOtpRequest req = new VerifyOtpRequest();
        req.setEmail("bob@uni.edu");
        req.setOtp("111111");
        assertThrows(IllegalArgumentException.class, () -> authService.verifyOtp(req));

        // Max attempts (5th incorrect attempt locks OTP)
        EmailOtp active = new EmailOtp();
        active.setEmail("bob@uni.edu");
        active.setOtpHash(hashOtp("bob@uni.edu", "222222"));
        active.setExpiresAt(LocalDateTime.now().plusMinutes(4));
        active.setAttempts(4);
        when(emailOtpRepository.findTopByEmailIgnoreCaseAndPurposeAndInvalidatedFalseOrderByCreatedAtDesc("bob@uni.edu", "REGISTRATION"))
                .thenReturn(Optional.of(active));

        req.setOtp("999999");
        assertThrows(OtpRateLimitException.class, () -> authService.verifyOtp(req));
        assertTrue(active.isInvalidated());

        // Reused OTP
        EmailOtp used = new EmailOtp();
        used.setEmail("bob@uni.edu");
        used.setOtpHash(hashOtp("bob@uni.edu", "333333"));
        used.setExpiresAt(LocalDateTime.now().plusMinutes(4));
        used.setVerifiedAt(LocalDateTime.now());
        when(emailOtpRepository.findTopByEmailIgnoreCaseAndPurposeAndInvalidatedFalseOrderByCreatedAtDesc("bob@uni.edu", "REGISTRATION"))
                .thenReturn(Optional.of(used));
        req.setOtp("333333");
        assertThrows(IllegalArgumentException.class, () -> authService.verifyOtp(req));
    }

    @Test
    void resendOtp_enforcesCooldown_andInvalidatesPreviousOtp() {
        AuthUser user = new AuthUser();
        user.setEmail("carol@uni.edu");
        user.setFullName("Carol");
        user.setRole("STUDENT");
        user.setAccountStatus("PENDING_VERIFICATION");
        when(authUserRepository.findByEmailIgnoreCase("carol@uni.edu")).thenReturn(Optional.of(user));

        EmailOtp recent = new EmailOtp();
        recent.setCreatedAt(LocalDateTime.now().minusSeconds(15));
        when(emailOtpRepository.findTopByEmailIgnoreCaseAndPurposeAndInvalidatedFalseOrderByCreatedAtDesc("carol@uni.edu", "REGISTRATION"))
                .thenReturn(Optional.of(recent));

        ResendOtpRequest resendReq = new ResendOtpRequest();
        resendReq.setEmail("carol@uni.edu");
        assertThrows(OtpRateLimitException.class, () -> authService.resendOtp(resendReq));

        // After 60s cooldown passes
        recent.setCreatedAt(LocalDateTime.now().minusSeconds(65));
        when(emailOtpRepository.findByEmailIgnoreCaseAndPurposeAndInvalidatedFalseAndVerifiedAtIsNull("carol@uni.edu", "REGISTRATION"))
                .thenReturn(List.of(recent));

        OtpInitiationResponse res = authService.resendOtp(resendReq);
        assertTrue(res.isSuccess());
        assertTrue(recent.isInvalidated());
        verify(otpEmailService, times(1)).sendOtpEmail(eq("carol@uni.edu"), eq("Carol"), anyString());
    }

    @Test
    void unverifiedUser_cannotLogin() {
        AuthUser user = new AuthUser();
        user.setUsername("unv@uni.edu");
        user.setPassword(passwordEncoder.encode("pass123"));
        user.setRole("STUDENT");
        user.setEnabled(false);
        user.setAccountStatus("PENDING_VERIFICATION");
        when(authUserRepository.findByUsernameIgnoreCase("unv@uni.edu")).thenReturn(Optional.of(user));

        LoginRequest loginReq = new LoginRequest();
        loginReq.setUsername("unv@uni.edu");
        loginReq.setPassword("pass123");
        assertThrows(AccountStatusException.class, () -> authService.login(loginReq));
    }

    @Test
    void smtpMissingConfig_throwsEmailDeliveryException_andNeverPretendsSuccess() {
        OtpEmailService unconfigured = new OtpEmailService(null);
        assertThrows(EmailDeliveryException.class,
                () -> unconfigured.sendOtpEmail("test@uni.edu", "Test", "123456"));

        org.springframework.mail.javamail.JavaMailSender mockSender =
                Mockito.mock(org.springframework.mail.javamail.JavaMailSender.class);
        OtpEmailService missingPassword = new OtpEmailService(mockSender);
        ReflectionTestUtils.setField(missingPassword, "mailHost", "smtp.gmail.com");
        ReflectionTestUtils.setField(missingPassword, "fromEmail", "noreply@academiax.edu");
        ReflectionTestUtils.setField(missingPassword, "mailPassword", "");
        EmailDeliveryException ex = assertThrows(EmailDeliveryException.class,
                () -> missingPassword.sendOtpEmail("inst@uni.edu", "Dr. Rao", "654321"));
        assertTrue(ex.getMessage().contains("MAIL_PASSWORD"));
    }

    @Test
    void instructorRegistration_createsPendingUser_sendsOtp_andNeverExposesOtp() {
        when(authUserRepository.existsByEmailIgnoreCase("dr.rao@uni.edu")).thenReturn(false);
        when(authUserRepository.existsByUsernameIgnoreCase("dr.rao@uni.edu")).thenReturn(false);
        when(emailOtpRepository.findByEmailIgnoreCaseAndPurposeAndInvalidatedFalseAndVerifiedAtIsNull(anyString(), anyString()))
                .thenReturn(List.of());

        InstructorRegisterRequest req = new InstructorRegisterRequest();
        req.setFullName("Dr. Rao");
        req.setEmail("dr.rao@uni.edu");
        req.setPassword("secret123");
        req.setConfirmPassword("secret123");
        req.setInstructorId("INST200");
        req.setDepartment("CSE");

        OtpInitiationResponse res = authService.registerInstructor(req);

        assertTrue(res.isSuccess());
        assertEquals("INSTRUCTOR", res.getRole());
        assertEquals("PENDING_VERIFICATION", res.getAccountStatus());
        assertEquals(600, res.getExpiresInSeconds());
        assertFalse(res.getMessage().matches(".*\\b\\d{6}\\b.*"));

        ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(otpEmailService, times(1)).sendOtpEmail(eq("dr.rao@uni.edu"), eq("Dr. Rao"), otpCaptor.capture());
        assertTrue(otpCaptor.getValue().matches("^\\d{6}$"));
    }

    @Test
    void smtpValidConfig_dispatchesMimeMessage() {
        org.springframework.mail.javamail.JavaMailSender mockSender =
                Mockito.mock(org.springframework.mail.javamail.JavaMailSender.class);
        jakarta.mail.internet.MimeMessage mimeMessage =
                new jakarta.mail.internet.MimeMessage((jakarta.mail.Session) null);
        when(mockSender.createMimeMessage()).thenReturn(mimeMessage);

        OtpEmailService configured = new OtpEmailService(mockSender);
        ReflectionTestUtils.setField(configured, "mailHost", "smtp.gmail.com");
        ReflectionTestUtils.setField(configured, "fromEmail", "noreply@academiax.edu");
        ReflectionTestUtils.setField(configured, "mailPassword", "test-app-password");

        configured.sendOtpEmail("dr.rao@uni.edu", "Dr. Rao", "654321");

        verify(mockSender, times(1)).send(mimeMessage);
    }
}
