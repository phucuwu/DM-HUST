package vn.edu.hust.dmhust.platform.mail;

import jakarta.mail.Address;
import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.platform.mail.MailDeliveryException.Failure;

/**
 * {@link MailPort} over SMTP (S2-F17 T104; moved from the identity module's credential mail of
 * 09-approval-record-s2-f12.md L-1). Settings come from the environment: {@code DMS_MAIL_HOST},
 * {@code DMS_MAIL_PORT} (default 587, STARTTLS), {@code DMS_MAIL_USERNAME}, {@code
 * DMS_MAIL_PASSWORD} and {@code DMS_MAIL_FROM}, the sender. Without a host or a sender every send
 * fails with {@link Failure#NOT_CONFIGURED}; nothing pretends to deliver.
 *
 * <p>STARTTLS is required, so nothing is sent in plaintext; the server's identity is checked; the
 * connect, read and write timeouts are 10 seconds; the client authenticates only when a username is
 * set.
 *
 * <p>Failure classes, from Spring's {@link MailException}:
 *
 * <ul>
 *   <li>{@link MailAuthenticationException}: {@link Failure#AUTH};
 *   <li>{@link MailParseException}, {@link MailPreparationException}, or a message that cannot be
 *       built: {@link Failure#INVALID};
 *   <li>{@link MailSendException} with a socket timeout anywhere in its causes: {@link
 *       Failure#TIMEOUT};
 *   <li>any other {@link MailSendException} with a cause: {@link Failure#CONNECT}. Spring gives a
 *       cause only when the connection to the server failed or broke ("Mail server connection
 *       failed", or closing it failed); a missing STARTTLS lands here;
 *   <li>a {@link MailSendException} whose per-message failures hold an I/O failure (the connection
 *       dropped while sending): {@link Failure#CONNECT};
 *   <li>one whose per-message failures carry an SMTP 4xx reply ("421", "451", "4.7.0 Try again
 *       later"): {@link Failure#TEMPORARY};
 *   <li>any other {@link MailSendException}, which lists only per-message failures, and any other
 *       {@link MailException}: {@link Failure#REJECTED}.
 * </ul>
 *
 * <p>One {@link MailSendException} is not a failure: "Failed to close server connection after
 * message sending" means the server accepted the message and only closing the connection failed, so
 * the send returns normally and the caller does not record or retry a delivered mail.
 */
// TRACE: US-S2-F12-003 AC-S2-F12-003-02
@Component
public final class SmtpMailPort implements MailPort {

  private static final String TIMEOUT_MS = "10000";
  private static final int MAX_CAUSE_DEPTH = 16;
  private static final Pattern TEMPORARY_REPLY = Pattern.compile("\\s*4\\d\\d[\\s-]");
  // Angus Mail: "Got bad greeting from SMTP host: <host>, port: <port>, response: 421 …".
  private static final Pattern TEMPORARY_GREETING = Pattern.compile("response:\\s*4\\d\\d[\\s-]");
  private static final String CONNECTION_FAILED = "Mail server connection failed";
  private static final String CLOSE_FAILED_AFTER_SENDING =
      "Failed to close server connection after message sending";

  private final JavaMailSender sender;
  private final String from;

  // TRACE: US-S2-F12-003 AC-S2-F12-003-02
  @Autowired
  public SmtpMailPort(
      @Value("${DMS_MAIL_HOST:}") String host,
      @Value("${DMS_MAIL_PORT:587}") int port,
      @Value("${DMS_MAIL_USERNAME:}") String username,
      @Value("${DMS_MAIL_PASSWORD:}") String password,
      @Value("${DMS_MAIL_FROM:}") String from) {
    this(configure(host, port, username, password), from);
  }

  /** For tests: sends through {@code sender}, which may be {@code null} (not configured). */
  SmtpMailPort(JavaMailSender sender, String from) {
    this.sender = sender;
    this.from = validSender(from);
  }

  /**
   * The sender address, or "" when it is missing or not one valid address: a malformed {@code
   * DMS_MAIL_FROM} is a configuration error (NOT_CONFIGURED), not a fault of each message.
   */
  private static String validSender(String from) {
    String candidate = from == null ? "" : from.strip();
    if (candidate.isEmpty()) {
      return "";
    }
    try {
      new InternetAddress(candidate, true).validate();
      return candidate;
    } catch (AddressException malformed) {
      return "";
    }
  }

  private static JavaMailSenderImpl configure(
      String host, int port, String username, String password) {
    if (host == null || host.isBlank()) {
      return null;
    }
    JavaMailSenderImpl configured = new JavaMailSenderImpl();
    configured.setHost(host.strip());
    configured.setPort(port);
    configured.setDefaultEncoding(StandardCharsets.UTF_8.name());
    Properties properties = configured.getJavaMailProperties();
    properties.put("mail.smtp.starttls.enable", "true");
    // Fail closed: never send a message (it may hold a temporary password) before TLS. Without
    // "required" JavaMail continues in plaintext when the server, or an on-path attacker, omits
    // STARTTLS.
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
    return configured;
  }

  // TRACE: US-S2-F12-003 AC-S2-F12-003-02
  @Override
  public void send(OutgoingMail mail) {
    if (sender == null || from.isEmpty()) {
      throw new MailDeliveryException(Failure.NOT_CONFIGURED);
    }
    MimeMessage message = buildMessage(mail);
    try {
      sender.send(message);
    } catch (MailException failure) {
      if (acceptedBeforeCloseFailed(failure)) {
        // The server accepted the message; only closing the connection failed. Reporting a
        // failure would make the caller record an undelivered mail or send it again.
        return;
      }
      // The cause is dropped on purpose: JavaMail's messages quote the recipient address.
      throw new MailDeliveryException(classify(failure));
    }
  }

  /**
   * Opens a batch session that reuses one Jakarta Mail {@link Transport} across messages when the
   * underlying sender is a {@link JavaMailSenderImpl}. Connection, timeout, and authentication
   * failures drop the transport so the next message in the batch opens a fresh connection; the
   * failed message is never retried blindly because a drop during DATA may already have been
   * accepted.
   */
  @Override
  public Batch openBatch() {
    if (sender == null || from.isEmpty()) {
      return mail -> {
        throw new MailDeliveryException(Failure.NOT_CONFIGURED);
      };
    }
    if (sender instanceof JavaMailSenderImpl impl) {
      return new SmtpBatch(impl);
    }
    return this::send;
  }

  private MimeMessage buildMessage(OutgoingMail mail) {
    try {
      MimeMessage message = sender.createMimeMessage();
      MimeMessageHelper helper =
          new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
      helper.setFrom(from);
      helper.setTo(mail.to());
      helper.setSubject(mail.subject());
      helper.setText(mail.body(), false);
      return message;
    } catch (MessagingException malformed) {
      throw new MailDeliveryException(Failure.INVALID);
    }
  }

  private final class SmtpBatch implements Batch {

    private final JavaMailSenderImpl impl;
    private Transport transport;

    private SmtpBatch(JavaMailSenderImpl impl) {
      this.impl = impl;
    }

    @Override
    public void send(OutgoingMail mail) {
      MimeMessage message = buildMessage(mail);
      Address[] recipients;
      try {
        message.saveChanges();
        recipients = message.getAllRecipients();
      } catch (MessagingException malformed) {
        throw new MailDeliveryException(Failure.INVALID);
      }
      if (recipients == null || recipients.length == 0) {
        throw new MailDeliveryException(Failure.INVALID);
      }
      ensureConnected();
      try {
        transport.sendMessage(message, recipients);
      } catch (MessagingException ex) {
        if (!transport.isConnected() || connectionBroke(ex) || timedOut(ex)) {
          closeTransport();
        }
        // The cause is dropped on purpose: JavaMail's messages quote the recipient address.
        throw new MailDeliveryException(classify(new MailSendException(Map.of(message, ex))));
      } catch (RuntimeException ex) {
        closeTransport();
        throw new MailDeliveryException(
            classify(new MailSendException(CONNECTION_FAILED, ex, Map.of())));
      }
    }

    private void ensureConnected() {
      if (transport != null && transport.isConnected()) {
        return;
      }
      closeTransport();
      String protocol = impl.getProtocol() != null ? impl.getProtocol() : "smtp";
      String username = impl.getUsername();
      String password = impl.getPassword();
      if (username != null && password == null) {
        password = "";
      }
      Transport next = null;
      try {
        Session session = impl.getSession();
        next = session.getTransport(protocol);
        next.connect(impl.getHost(), impl.getPort(), username, password);
        this.transport = next;
      } catch (AuthenticationFailedException ex) {
        closeQuietly(next);
        throw new MailDeliveryException(classify(new MailAuthenticationException(ex)));
      } catch (MessagingException | RuntimeException ex) {
        closeQuietly(next);
        throw new MailDeliveryException(
            classify(new MailSendException(CONNECTION_FAILED, ex, Map.of())));
      }
    }

    private void closeTransport() {
      Transport current = this.transport;
      this.transport = null;
      closeQuietly(current);
    }

    private void closeQuietly(Transport target) {
      if (target == null) {
        return;
      }
      try {
        target.close();
      } catch (MessagingException | RuntimeException ignored) {
        // Closing/QUIT failures never undo already-accepted messages.
      }
    }

    @Override
    public void close() {
      closeTransport();
    }
  }

  /**
   * Spring's {@code JavaMailSenderImpl} throws this {@link MailSendException}, with no failed
   * message, when the message was sent and only closing the connection (QUIT) failed or timed out.
   */
  static boolean acceptedBeforeCloseFailed(MailException failure) {
    if (!(failure instanceof MailSendException send) || !send.getFailedMessages().isEmpty()) {
      return false;
    }
    String message = send.getMessage();
    return message != null && message.startsWith(CLOSE_FAILED_AFTER_SENDING);
  }

  static Failure classify(MailException failure) {
    if (failure instanceof MailAuthenticationException) {
      // "454 4.7.0 Too many login attempts, try again later" is temporary, not bad credentials.
      return temporaryReply(failure.getCause()) ? Failure.TEMPORARY : Failure.AUTH;
    }
    if (failure instanceof MailParseException || failure instanceof MailPreparationException) {
      return Failure.INVALID;
    }
    if (failure instanceof MailSendException send) {
      String springMessage = send.getMessage();
      if (springMessage != null && springMessage.startsWith(CONNECTION_FAILED)) {
        // Spring fills the failed-message map with the connect exception too, so the connect phase
        // (including a refused STARTTLS) is recognised first.
        Throwable cause = send.getCause();
        if (cause != null && timedOut(cause)) {
          return Failure.TIMEOUT;
        }
        // A "421" greeting or a 4xx answer to STARTTLS: the server asks to try again later.
        return temporaryReply(cause) ? Failure.TEMPORARY : Failure.CONNECT;
      }
      List<Throwable> perMessage = List.of(send.getMessageExceptions());
      if (!perMessage.isEmpty()) {
        // A failed message decides the class, whatever happened to the connection afterwards
        // ("Failed to close server connection after message failures" carries the QUIT failure as
        // its cause and the real refusal per message).
        if (perMessage.stream().anyMatch(SmtpMailPort::timedOut)) {
          return Failure.TIMEOUT;
        }
        if (perMessage.stream().anyMatch(SmtpMailPort::temporaryReply)) {
          return Failure.TEMPORARY;
        }
        if (perMessage.stream().anyMatch(SmtpMailPort::connectionBroke)) {
          return Failure.CONNECT;
        }
        return Failure.REJECTED;
      }
      if (send.getCause() != null) {
        return timedOut(send.getCause()) ? Failure.TIMEOUT : Failure.CONNECT;
      }
      return Failure.REJECTED;
    }
    return Failure.REJECTED;
  }

  /** An I/O failure while the message was being sent: the connection dropped, not a refusal. */
  private static boolean connectionBroke(Throwable root) {
    Throwable current = root;
    for (int depth = 0; current != null && depth < MAX_CAUSE_DEPTH; depth++) {
      if (current instanceof IOException) {
        return true;
      }
      current = current.getCause();
    }
    return false;
  }

  /**
   * An SMTP 4xx reply. JavaMail's SMTP exceptions carry the server's reply as their message, which
   * starts with the reply code; the message is only matched here and never kept.
   */
  private static boolean temporaryReply(Throwable root) {
    Throwable current = root;
    for (int depth = 0; current != null && depth < MAX_CAUSE_DEPTH; depth++) {
      String message = current.getMessage();
      if (message != null
          && (TEMPORARY_REPLY.matcher(message).lookingAt()
              || TEMPORARY_GREETING.matcher(message).find())) {
        return true;
      }
      current = current.getCause();
    }
    return false;
  }

  private static boolean timedOut(Throwable root) {
    Throwable current = root;
    for (int depth = 0; current != null && depth < MAX_CAUSE_DEPTH; depth++) {
      if (current instanceof SocketTimeoutException) {
        return true;
      }
      current = current.getCause();
    }
    return false;
  }
}
