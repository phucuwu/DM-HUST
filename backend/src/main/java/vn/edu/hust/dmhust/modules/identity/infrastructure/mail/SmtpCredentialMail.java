package vn.edu.hust.dmhust.modules.identity.infrastructure.mail;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Properties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.identity.application.account.port.CredentialMail;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * {@link CredentialMail} over SMTP (09-approval-record-s2-f12.md L-1). Settings come from the
 * environment: {@code DMS_MAIL_HOST}, {@code DMS_MAIL_PORT} (default 587, STARTTLS), {@code
 * DMS_MAIL_USERNAME}, {@code DMS_MAIL_PASSWORD} and {@code DMS_MAIL_FROM}. Without a host or a
 * sender every send fails, and the caller records the failure; nothing pretends to deliver.
 */
// TRACE: US-S2-F12-003 AC-S2-F12-003-02
@Component
public final class SmtpCredentialMail implements CredentialMail {

  private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");
  private static final String TIMEOUT_MS = "10000";

  private final JavaMailSenderImpl sender;
  private final String from;
  private final BusinessCalendar calendar;

  public SmtpCredentialMail(
      @Value("${DMS_MAIL_HOST:}") String host,
      @Value("${DMS_MAIL_PORT:587}") int port,
      @Value("${DMS_MAIL_USERNAME:}") String username,
      @Value("${DMS_MAIL_PASSWORD:}") String password,
      @Value("${DMS_MAIL_FROM:}") String from,
      BusinessCalendar calendar) {
    this.from = from == null ? "" : from.strip();
    this.calendar = calendar;
    if (host == null || host.isBlank()) {
      this.sender = null;
      return;
    }
    JavaMailSenderImpl configured = new JavaMailSenderImpl();
    configured.setHost(host.strip());
    configured.setPort(port);
    Properties properties = configured.getJavaMailProperties();
    properties.put("mail.smtp.starttls.enable", "true");
    // Fail closed: never send a temporary password before TLS. Without "required" JavaMail
    // continues in plaintext when the server, or an on-path attacker, omits STARTTLS.
    properties.put("mail.smtp.starttls.required", "true");
    properties.put("mail.smtp.ssl.checkserveridentity", "true");
    properties.put("mail.smtp.connectiontimeout", TIMEOUT_MS);
    properties.put("mail.smtp.timeout", TIMEOUT_MS);
    properties.put("mail.smtp.writetimeout", TIMEOUT_MS);
    if (username != null && !username.isBlank()) {
      configured.setUsername(username.strip());
      configured.setPassword(password);
      properties.put("mail.smtp.auth", "true");
    }
    this.sender = configured;
  }

  @Override
  public void sendTemporaryPassword(String email, String temporaryPassword, Instant expiresAt) {
    if (sender == null || from.isEmpty()) {
      throw new CredentialMailException("Mail transport is not configured", null);
    }
    SimpleMailMessage message = new SimpleMailMessage();
    message.setFrom(from);
    message.setTo(email);
    message.setSubject("DMS - Mật khẩu tạm thời / Temporary password");
    message.setText(
        "Mật khẩu tạm thời của bạn: "
            + temporaryPassword
            + "\nMật khẩu này hết hạn lúc "
            + TIME.format(expiresAt.atZone(calendar.zone()))
            + ". Hãy đăng nhập và đổi mật khẩu trước thời điểm đó.\n\n"
            + "Your temporary password: "
            + temporaryPassword
            + "\nIt expires at "
            + TIME.format(expiresAt.atZone(calendar.zone()))
            + ". Sign in and change it before then.\n");
    try {
      sender.send(message);
    } catch (MailException failure) {
      throw new CredentialMailException("The mail server did not accept the message", failure);
    }
  }
}
