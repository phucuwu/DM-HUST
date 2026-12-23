package vn.edu.hust.dmhust.modules.identity.infrastructure.mail;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.identity.application.account.port.CredentialMail;
import vn.edu.hust.dmhust.platform.mail.MailDeliveryException;
import vn.edu.hust.dmhust.platform.mail.MailPort;
import vn.edu.hust.dmhust.platform.mail.OutgoingMail;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * {@link CredentialMail} over the platform {@link MailPort} (09-approval-record-s2-f12.md L-1;
 * S2-F17 T104). It builds each subject and body and hands them to the port, which sends over SMTP
 * with STARTTLS required ({@code platform.mail.SmtpMailPort}). Without a mail server every send
 * fails, and the caller records the failure; nothing pretends to deliver.
 */
// TRACE: US-S2-F12-003 AC-S2-F12-003-02
@Component
public final class SmtpCredentialMail implements CredentialMail {

  private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

  private final MailPort mail;
  private final BusinessCalendar calendar;

  public SmtpCredentialMail(MailPort mail, BusinessCalendar calendar) {
    this.mail = mail;
    this.calendar = calendar;
  }

  @Override
  public void sendTemporaryPassword(String email, String temporaryPassword, Instant expiresAt) {
    String until = until(expiresAt);
    send(
        email,
        "DMS - Mật khẩu tạm thời / Temporary password",
        "Mật khẩu tạm thời của bạn: "
            + temporaryPassword
            + "\nMật khẩu này hết hạn lúc "
            + until
            + ". Hãy đăng nhập và đổi mật khẩu trước thời điểm đó.\n\n"
            + "Your temporary password: "
            + temporaryPassword
            + "\nIt expires at "
            + until
            + ". Sign in and change it before then.\n");
  }

  // TRACE: US-S2-F12-005 AC-S2-F12-005-01
  @Override
  public void sendPasswordResetLink(String email, String link, Instant expiresAt) {
    String until = until(expiresAt);
    send(
        email,
        "DMS - Đặt lại mật khẩu / Reset your password",
        "Mở liên kết sau để đặt mật khẩu mới (dùng một lần, hết hạn lúc "
            + until
            + "):\n"
            + link
            + "\nNếu bạn không yêu cầu, hãy bỏ qua email này.\n\n"
            + "Open this link to choose a new password (single use, expires at "
            + until
            + "):\n"
            + link
            + "\nIf you did not ask for it, ignore this email.\n");
  }

  // TRACE: US-S2-F12-004 AC-S2-F12-004-01
  @Override
  public void sendReplacementConfirmation(String email, String link, Instant expiresAt) {
    String until = until(expiresAt);
    send(
        email,
        "DMS - Xác nhận cấp lại mật khẩu tạm thời / Confirm a new temporary password",
        "Mở liên kết sau để nhận mật khẩu tạm thời mới (dùng một lần, hết hạn lúc "
            + until
            + "):\n"
            + link
            + "\nNếu bạn không yêu cầu, hãy bỏ qua email này.\n\n"
            + "Open this link to receive a new temporary password (single use, expires at "
            + until
            + "):\n"
            + link
            + "\nIf you did not ask for it, ignore this email.\n");
  }

  private String until(Instant expiresAt) {
    return TIME.format(expiresAt.atZone(calendar.zone()));
  }

  private void send(String email, String subject, String text) {
    OutgoingMail message;
    try {
      message = new OutgoingMail(email, subject, text);
    } catch (IllegalArgumentException noAddress) {
      throw new CredentialMailException("The account has no email address", noAddress);
    }
    try {
      mail.send(message);
    } catch (MailDeliveryException failure) {
      throw new CredentialMailException(
          failure.failure() == MailDeliveryException.Failure.NOT_CONFIGURED
              ? "Mail transport is not configured"
              : "The mail server did not accept the message",
          failure);
    }
  }
}
