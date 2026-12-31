package vn.edu.hust.dmhust.platform.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.util.Map;
import java.util.Properties;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.util.ReflectionTestUtils;
import vn.edu.hust.dmhust.platform.mail.MailDeliveryException.Failure;

/** The platform SMTP port: message shape, failure classes without the address, and TLS. */
class SmtpMailPortTest {

  private static final String FROM = "DMS <sender@example.test>";
  private static final String TO = "owner@example.test";

  private final JavaMailSender sender = mock(JavaMailSender.class);

  private SmtpMailPort port() {
    when(sender.createMimeMessage())
        .thenAnswer(ignored -> new MimeMessage(Session.getInstance(new Properties())));
    return new SmtpMailPort(sender, FROM);
  }

  @Test
  @Tag("AC-S2-F12-003-02")
  void aMessageHasTheSenderTheRecipientTheSubjectAndAUtf8Body() throws Exception {
    port().send(new OutgoingMail(TO, "DMS - Mật khẩu tạm thời", "Mật khẩu tạm thời: ạ"));

    ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
    verify(sender).send(sent.capture());
    MimeMessage message = sent.getValue();
    message.saveChanges();
    assertThat(message.getFrom()).containsExactly(new InternetAddress(FROM));
    assertThat(message.getAllRecipients()).containsExactly(new InternetAddress(TO));
    assertThat(message.getSubject()).isEqualTo("DMS - Mật khẩu tạm thời");
    assertThat(message.getContentType()).containsIgnoringCase("text/plain").contains("UTF-8");
    assertThat(message.getContent()).isEqualTo("Mật khẩu tạm thời: ạ");
  }

  @Test
  @Tag("AC-S2-F12-003-02")
  void aMailExceptionBecomesADeliveryFailureThatNamesNoAddress() {
    SmtpMailPort port = port();
    MessagingException quotingTheAddress =
        new MessagingException("550 5.1.1 <" + TO + ">: Recipient address rejected");
    doThrow(new MailSendException(Map.of(new Object(), quotingTheAddress)))
        .when(sender)
        .send(any(MimeMessage.class));

    assertThatThrownBy(() -> port.send(new OutgoingMail(TO, "subject", "body")))
        .isInstanceOfSatisfying(
            MailDeliveryException.class,
            failure -> {
              assertThat(failure.failure()).isEqualTo(Failure.REJECTED);
              assertThat(failure.getMessage()).doesNotContain(TO).doesNotContain("example.test");
              assertThat(failure.getCause()).isNull();
            });
  }

  @Test
  @Tag("AC-S2-F12-003-02")
  void aMessageAcceptedBeforeTheConnectionFailedToCloseIsDelivered() {
    SmtpMailPort port = port();
    doThrow(
            new MailSendException(
                "Failed to close server connection after message sending",
                new MessagingException("QUIT", new SocketTimeoutException("timed out"))))
        .when(sender)
        .send(any(MimeMessage.class));

    port.send(new OutgoingMail(TO, "subject", "body"));

    verify(sender).send(any(MimeMessage.class));
  }

  @Test
  @Tag("AC-S2-F12-003-02")
  void aRefusalFollowedByACloseFailureIsStillARefusal() {
    MailSendException afterFailures =
        new MailSendException(
            "Failed to close server connection after message failures",
            new MessagingException("QUIT"),
            Map.of(new Object(), new MessagingException("550 rejected")));

    assertThat(SmtpMailPort.acceptedBeforeCloseFailed(afterFailures)).isFalse();
    assertThat(classify(afterFailures)).isEqualTo(Failure.REJECTED);

    MailSendException timedOutQuitAfterRefusal =
        new MailSendException(
            "Failed to close server connection after message failures",
            new MessagingException("QUIT", new SocketTimeoutException("timed out")),
            Map.of(new Object(), new MessagingException("550 5.1.1 Recipient address rejected")));
    assertThat(classify(timedOutQuitAfterRefusal)).isEqualTo(Failure.REJECTED);
  }

  @Test
  @Tag("AC-S2-F12-003-02")
  void aTransientFailureAfterConnectingIsNotARefusal() {
    assertThat(
            classify(
                new MailSendException(
                    Map.of(
                        new Object(),
                        new MessagingException("send", new SocketException("Connection reset"))))))
        .isEqualTo(Failure.CONNECT);
    assertThat(
            classify(
                new MailSendException(
                    Map.of(new Object(), new MessagingException("421 4.7.0 Try again later")))))
        .isEqualTo(Failure.TEMPORARY);
    assertThat(
            classify(
                new MailSendException(
                    Map.of(
                        new Object(),
                        new MessagingException("451-4.3.0 Mail server temporarily rejected")))))
        .isEqualTo(Failure.TEMPORARY);
    assertThat(
            classify(
                new MailSendException(
                    Map.of(
                        new Object(),
                        new MessagingException("550 5.1.1 Recipient address rejected")))))
        .isEqualTo(Failure.REJECTED);
  }

  @Test
  @Tag("AC-S2-F12-003-02")
  void aMalformedSenderIsNotConfiguredAndNothingIsSent() {
    SmtpMailPort port = new SmtpMailPort(sender, "DMS sender@example.test");

    assertThatThrownBy(() -> port.send(new OutgoingMail(TO, "subject", "body")))
        .isInstanceOfSatisfying(
            MailDeliveryException.class,
            failure -> assertThat(failure.failure()).isEqualTo(Failure.NOT_CONFIGURED));
    verify(sender, never()).send(any(MimeMessage.class));
  }

  // Built as Spring's JavaMailSenderImpl builds them: a connect failure is also every message's.
  private static final MessagingException CONNECT_REFUSED =
      new MessagingException("connect", new ConnectException("refused"));
  private static final MessagingException CONNECT_TIMED_OUT =
      new MessagingException("read", new SocketTimeoutException("timed out"));

  @Test
  @Tag("AC-S2-F12-003-02")
  void aRefusedStarttlsAtConnectIsAConnectionFailure() {
    MessagingException noStarttls =
        new MessagingException("STARTTLS is required but host does not support STARTTLS");
    assertThat(
            classify(
                new MailSendException(
                    "Mail server connection failed", noStarttls, Map.of(new Object(), noStarttls))))
        .isEqualTo(Failure.CONNECT);
  }

  @Test
  @Tag("AC-S2-F12-003-02")
  void aTemporaryRefusalAtLoginOrConnectIsTemporary() {
    assertThat(
            classify(
                new MailAuthenticationException(
                    new MessagingException("454 4.7.0 Too many login attempts, try again later"))))
        .isEqualTo(Failure.TEMPORARY);
    assertThat(classify(new MailAuthenticationException(new MessagingException("535 5.7.8 bad"))))
        .isEqualTo(Failure.AUTH);
    // The text Angus Mail 2.0.5 throws for a 421 greeting.
    MessagingException busy =
        new MessagingException(
            "Got bad greeting from SMTP host: smtp.example.test, port: 587, response: 421 4.7.0"
                + " Try again later");
    assertThat(
            classify(
                new MailSendException(
                    "Mail server connection failed", busy, Map.of(new Object(), busy))))
        .isEqualTo(Failure.TEMPORARY);
  }

  @Test
  void eachSpringMailFailureHasAShortFailureClass() {
    assertThat(classify(new MailAuthenticationException("535 bad credentials")))
        .isEqualTo(Failure.AUTH);
    assertThat(
            classify(
                new MailSendException(
                    "Mail server connection failed",
                    CONNECT_REFUSED,
                    Map.of(new Object(), CONNECT_REFUSED))))
        .isEqualTo(Failure.CONNECT);
    assertThat(
            classify(
                new MailSendException(
                    "Mail server connection failed",
                    CONNECT_TIMED_OUT,
                    Map.of(new Object(), CONNECT_TIMED_OUT))))
        .isEqualTo(Failure.TIMEOUT);
    assertThat(
            classify(
                new MailSendException(
                    Map.of(new Object(), new MessagingException("io", new IOException("x"))))))
        .isEqualTo(Failure.CONNECT);
  }

  @Test
  @Tag("AC-S2-F12-003-02")
  void withoutAHostOrASenderNothingIsSentAndTheSendFails() {
    SmtpMailPort noHost = new SmtpMailPort("", 587, "", "", FROM);
    assertThatThrownBy(() -> noHost.send(new OutgoingMail(TO, "s", "b")))
        .isInstanceOfSatisfying(
            MailDeliveryException.class,
            failure -> assertThat(failure.failure()).isEqualTo(Failure.NOT_CONFIGURED));

    SmtpMailPort noSender = new SmtpMailPort(sender, " ");
    assertThatThrownBy(() -> noSender.send(new OutgoingMail(TO, "s", "b")))
        .isInstanceOf(MailDeliveryException.class);
    verify(sender, never()).send(any(MimeMessage.class));
  }

  @Test
  void anOutgoingMailNeedsARecipientAndHidesItsContent() {
    assertThatThrownBy(() -> new OutgoingMail(" ", "s", "b"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(new OutgoingMail(TO, "s", "secret").toString())
        .doesNotContain(TO)
        .doesNotContain("secret");
  }

  @Test
  @Tag("AC-S2-F12-003-02")
  void tlsIsRequiredAndTheServerIdentityIsChecked() {
    SmtpMailPort port =
        new SmtpMailPort(
            "smtp.example.test", 587, "sender@example.test", "synthetic-app-password", FROM);

    JavaMailSenderImpl configured =
        (JavaMailSenderImpl) ReflectionTestUtils.getField(port, "sender");

    assertThat(configured).isNotNull();
    assertThat(configured.getHost()).isEqualTo("smtp.example.test");
    assertThat(configured.getPort()).isEqualTo(587);
    assertThat(configured.getJavaMailProperties())
        .containsEntry("mail.smtp.starttls.enable", "true")
        .containsEntry("mail.smtp.starttls.required", "true")
        .containsEntry("mail.smtp.ssl.checkserveridentity", "true")
        .containsEntry("mail.smtp.connectiontimeout", "10000")
        .containsEntry("mail.smtp.timeout", "10000")
        .containsEntry("mail.smtp.writetimeout", "10000")
        .containsEntry("mail.smtp.auth", "true");
  }

  @Test
  void withoutAUsernameTheClientDoesNotAuthenticate() {
    SmtpMailPort port = new SmtpMailPort("smtp.example.test", 587, "", "", FROM);

    JavaMailSenderImpl configured =
        (JavaMailSenderImpl) ReflectionTestUtils.getField(port, "sender");

    assertThat(configured).isNotNull();
    assertThat(configured.getUsername()).isNull();
    assertThat(configured.getJavaMailProperties()).doesNotContainKey("mail.smtp.auth");
  }

  @Test
  @Tag("AC-S2-F12-003-02")
  void batchSessionReusesOneStarttlsAuthenticatedConnectionAcrossMessages() throws Exception {
    try (MockStarttlsSmtpServer smtp = MockStarttlsSmtpServer.start()) {
      SmtpMailPort port = smtp.mailPort(10_000);
      try (MailPort.Batch batch = port.openBatch()) {
        for (int i = 0; i < 10; i++) {
          batch.send(new OutgoingMail("u" + i + "@example.test", "Sub " + i, "Body " + i));
        }
      }

      assertThat(smtp.connections()).isEqualTo(1);
      assertThat(smtp.starttlsHandshakes()).isEqualTo(1);
      assertThat(smtp.authCommands()).isEqualTo(1);
      assertThat(smtp.messagesAccepted()).isEqualTo(10);
    }
  }

  @Test
  @Tag("AC-S2-F12-003-02")
  void batchSessionReconnectsAfterDroppedConnectionWithoutDuplicatingAcceptedMessages()
      throws Exception {
    try (MockStarttlsSmtpServer smtp = MockStarttlsSmtpServer.start()) {
      smtp.dropAfterAccept(accepted -> accepted == 3);
      SmtpMailPort port = smtp.mailPort(10_000);
      int succeeded = 0;
      int connectFailures = 0;
      try (MailPort.Batch batch = port.openBatch()) {
        for (int i = 0; i < 8; i++) {
          try {
            batch.send(new OutgoingMail("u" + i + "@example.test", "Sub " + i, "Body " + i));
            succeeded++;
          } catch (MailDeliveryException ex) {
            assertThat(ex.failure()).isEqualTo(Failure.CONNECT);
            connectFailures++;
          }
        }
      }

      assertThat(succeeded + connectFailures).isEqualTo(8);
      assertThat(smtp.messagesAccepted()).isEqualTo(succeeded);
      assertThat(smtp.connections()).isEqualTo(2);
      assertThat(smtp.starttlsHandshakes()).isEqualTo(2);
      assertThat(smtp.authCommands()).isEqualTo(2);
      assertThat(smtp.recipients()).hasSize(succeeded).doesNotHaveDuplicates();
    }
  }

  @Test
  @Tag("AC-S2-F12-003-02")
  void batchSessionKeepsConnectionOpenAfterRecipientRejection() throws Exception {
    try (MockStarttlsSmtpServer smtp = MockStarttlsSmtpServer.start()) {
      smtp.rejectRcptAttempt(2);
      SmtpMailPort port = smtp.mailPort(10_000);
      int succeeded = 0;
      int rejected = 0;
      try (MailPort.Batch batch = port.openBatch()) {
        for (int i = 0; i < 4; i++) {
          try {
            batch.send(new OutgoingMail("u" + i + "@example.test", "Sub " + i, "Body " + i));
            succeeded++;
          } catch (MailDeliveryException ex) {
            assertThat(ex.failure()).isEqualTo(Failure.REJECTED);
            rejected++;
          }
        }
      }

      assertThat(succeeded).isEqualTo(3);
      assertThat(rejected).isEqualTo(1);
      assertThat(smtp.connections()).isEqualTo(1);
      assertThat(smtp.messagesAccepted()).isEqualTo(3);
    }
  }

  @Test
  @Tag("AC-S2-F12-003-02")
  void batchSessionRefusesServerWithoutStarttlsAndIgnoresQuitFailure() throws Exception {
    try (MockStarttlsSmtpServer smtp = MockStarttlsSmtpServer.start()) {
      smtp.offerStarttls(false);
      SmtpMailPort port = smtp.mailPort(5_000);
      try (MailPort.Batch batch = port.openBatch()) {
        assertThatThrownBy(() -> batch.send(new OutgoingMail(TO, "s", "secret")))
            .isInstanceOfSatisfying(
                MailDeliveryException.class,
                failure -> assertThat(failure.failure()).isEqualTo(Failure.CONNECT));
      }
      assertThat(smtp.authCommands()).isZero();
      assertThat(smtp.messagesAccepted()).isZero();
    }

    try (MockStarttlsSmtpServer smtp = MockStarttlsSmtpServer.start()) {
      smtp.failOnQuit(true);
      SmtpMailPort port = smtp.mailPort(5_000);
      try (MailPort.Batch batch = port.openBatch()) {
        batch.send(new OutgoingMail(TO, "s", "body"));
      }
      assertThat(smtp.messagesAccepted()).isEqualTo(1);
      assertThat(smtp.quitFailCount()).isEqualTo(1);
    }

    SmtpMailPort unconfigured = new SmtpMailPort("", 587, "", "", FROM);
    try (MailPort.Batch batch = unconfigured.openBatch()) {
      assertThatThrownBy(() -> batch.send(new OutgoingMail(TO, "s", "body")))
          .isInstanceOfSatisfying(
              MailDeliveryException.class,
              failure -> assertThat(failure.failure()).isEqualTo(Failure.NOT_CONFIGURED));
    }
  }

  private static Failure classify(MailException failure) {
    return SmtpMailPort.classify(failure);
  }
}
