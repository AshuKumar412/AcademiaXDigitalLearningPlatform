package soa.authservice.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;
import soa.authservice.exception.EmailDeliveryException;

@Service
public class OtpEmailService {

    private static final Logger log = LoggerFactory.getLogger(OtpEmailService.class);

    private final JavaMailSender mailSender;

    @Value("${spring.mail.host:smtp.gmail.com}")
    private String mailHost;

    @Value("${spring.mail.username:shrivastava.ashukumar2005@gmail.com}")
    private String fromEmail;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    public OtpEmailService(@Autowired(required = false) JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendOtpEmail(String toEmail, String fullName, String otp) {
        if (mailSender == null) {
            throw new EmailDeliveryException(
                    "SMTP mail delivery is not configured (JavaMailSender unavailable). Check MAIL_HOST and MAIL_PORT.");
        }
        if (mailHost == null || mailHost.isBlank()) {
            throw new EmailDeliveryException(
                    "SMTP mail delivery is not configured (missing MAIL_HOST). Cannot send verification OTP.");
        }
        if (fromEmail == null || fromEmail.isBlank()) {
            throw new EmailDeliveryException(
                    "SMTP mail delivery is not configured (missing MAIL_USERNAME). Cannot send verification OTP.");
        }
        if (mailPassword == null || mailPassword.isBlank()) {
            throw new EmailDeliveryException(
                    "SMTP mail delivery is not configured (missing MAIL_PASSWORD). Set MAIL_PASSWORD in environment variables to send verification OTP.");
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromEmail, "AcademiaX University Portal");
            helper.setTo(toEmail);
            helper.setSubject("Verify Your AcademiaX Account");
            helper.setText(buildHtmlTemplate(fullName, otp), true);

            mailSender.send(message);
            log.info("Verification OTP email dispatched to {}", maskEmail(toEmail));
        } catch (EmailDeliveryException e) {
            throw e;
        } catch (Exception e) {
            log.error("SMTP delivery failed for {}: {}", maskEmail(toEmail), e.getMessage());
            throw new EmailDeliveryException(
                    "Unable to deliver verification email via SMTP. Please try again later.");
        }
    }

    private String buildHtmlTemplate(String fullName, String otp) {
        String safeName = escapeHtml(fullName != null && !fullName.isBlank() ? fullName.trim() : "User");
        String safeOtp = escapeHtml(otp);

        return """
            <!DOCTYPE html>
            <html lang="en">
            <head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1.0"></head>
            <body style="margin:0;padding:0;background-color:#f1f5f9;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;">
              <table width="100%%" cellpadding="0" cellspacing="0" style="padding:32px 16px;">
                <tr>
                  <td align="center">
                    <table width="100%%" style="max-width:560px;background:#ffffff;border-radius:16px;overflow:hidden;border:1px solid #e2e8f0;">
                      <tr>
                        <td style="background:#0f172a;padding:28px 32px;text-align:left;">
                          <div style="font-size:24px;font-weight:800;color:#ffffff;letter-spacing:-0.5px;">AcademiaX</div>
                          <div style="font-size:12px;color:#a5b4fc;margin-top:4px;">Your Future. Your Courses. Your Success.</div>
                        </td>
                      </tr>
                      <tr>
                        <td style="padding:32px;">
                          <h1 style="margin:0 0 12px;font-size:20px;color:#0f172a;">Verify Your Email Address</h1>
                          <p style="margin:0 0 16px;font-size:15px;line-height:1.6;color:#334155;">
                            Hello <strong>%s</strong>,
                          </p>
                          <p style="margin:0 0 24px;font-size:15px;line-height:1.6;color:#334155;">
                            Thank you for registering with <strong>AcademiaX</strong>. Use the six-digit verification code below to verify your email address and complete your account setup:
                          </p>
                          <div style="background:#eef2ff;border:1px solid #c7d2fe;border-radius:12px;padding:20px;text-align:center;margin:0 0 24px;">
                            <div style="font-size:32px;font-weight:800;letter-spacing:10px;color:#4338ca;font-family:monospace;">%s</div>
                            <div style="font-size:12px;color:#4f46e5;margin-top:8px;font-weight:600;">Valid for 10 minutes • Single-use only</div>
                          </div>
                          <p style="margin:0 0 12px;font-size:13px;line-height:1.5;color:#64748b;">
                            <strong>Security Notice:</strong> Never share this code with anyone. AcademiaX staff will never ask for your verification code.
                          </p>
                          <p style="margin:0;font-size:13px;line-height:1.5;color:#64748b;">
                            If you did not request this account, you can safely ignore this email.
                          </p>
                        </td>
                      </tr>
                      <tr>
                        <td style="background:#f8fafc;padding:20px 32px;border-top:1px solid #e2e8f0;text-align:center;font-size:12px;color:#94a3b8;">
                          AcademiaX — Higher Education Course Enrollment &amp; Tuition Processing System
                        </td>
                      </tr>
                    </table>
                  </td>
                </tr>
              </table>
            </body>
            </html>
            """.formatted(safeName, safeOtp);
    }

    private String escapeHtml(String input) {
        if (input == null) return "";
        return input.replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\"", "&quot;")
                    .replace("'", "&#39;");
    }

    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "***";
        String[] parts = email.split("@", 2);
        String local = parts[0];
        String visible = local.length() <= 2 ? local.substring(0, 1) : local.substring(0, 2);
        return visible + "***@" + parts[1];
    }
}
