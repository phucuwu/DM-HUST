package vn.edu.hust.dmhust.modules.identity.infrastructure.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.identity.application.account.port.CredentialMail;
import vn.edu.hust.dmhust.platform.mail.MailDeliveryException;
import vn.edu.hust.dmhust.platform.mail.MailDeliveryException.Failure;
import vn.edu.hust.dmhust.platform.mail.OutgoingMail;
import vn.edu.hust.dmhust.platform.mail.SmtpMailPort;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * Credential mail builds its messages and sends them through the platform mail port, which never
 * sends a temporary password before TLS (AC-S2-F12-003-02).
 */
class SmtpCredentialMailTest {

  private static final Instant NOW = Instant.parse("2026-12-10T02:00:00Z");
  private static final BusinessCalendar CALENDAR =
      new BusinessCalendar(Clock.fixed(NOW, ZoneOffset.UTC));

  @Test
  @Tag("AC-S2-F12-003-02")
  void aServerWithoutStarttlsReceivesNoCredentialsAndNoMessage() throws Exception {
    List<String> commands = new CopyOnWriteArrayList<>();
    try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
      Thread fake =
          Thread.ofPlatform().daemon().start(() -> serveWithoutStarttls(server, commands));
      SmtpCredentialMail mail =
          new SmtpCredentialMail(
              new SmtpMailPort(
                  server.getInetAddress().getHostAddress(),
                  server.getLocalPort(),
                  "sender@example.test",
                  "synthetic-app-password",
                  "DMS <sender@example.test>"),
              CALENDAR);

      assertThatThrownBy(() ->
              mail.sendTemporaryPassword(
                  "owner@example.test", "Temp-Secret-123", NOW.plusSeconds(3600)))
          .isInstanceOf(CredentialMail.CredentialMailException.class)
          .cause()
          .isInstanceOfSatisfying(
              MailDeliveryException.class,
              failure -> assertThat(failure.failure()).isEqualTo(Failure.CONNECT));
      fake.join(TimeUnit.SECONDS.toMillis(5));
    }

    // A connection reset during the greeting can leave nothing recorded; either way, nothing past
    // EHLO may arrive.
    assertThat(commands)
        .as("nothing after EHLO but QUIT reaches a server that offers no STARTTLS")
        .allSatisfy(command ->
            assertThat(command.toUpperCase(Locale.ROOT).matches("^(EHLO|QUIT)\\b.*"))
                .as(command)
                .isTrue());
    assertThat(String.join("\n", commands)).doesNotContain("Temp-Secret-123");
  }

  @Test
  void eachMessageGoesThroughThePlatformMailPort() {
    List<OutgoingMail> sent = new CopyOnWriteArrayList<>();
    SmtpCredentialMail mail = new SmtpCredentialMail(sent::add, CALENDAR);

    mail.sendTemporaryPassword("owner@example.test", "Temp-Secret-123", NOW.plusSeconds(3600));

    assertThat(sent)
        .singleElement()
        .satisfies(message -> {
          assertThat(message.to()).isEqualTo("owner@example.test");
          assertThat(message.subject()).isEqualTo("DMS - Mật khẩu tạm thời / Temporary password");
          assertThat(message.body()).contains("Temp-Secret-123").contains("10:00 10/12/2026");
        });
  }

  @Test
  void aDeliveryFailureBecomesACredentialMailFailureWithoutTheAddress() {
    SmtpCredentialMail mail =
        new SmtpCredentialMail(
            message -> {
              throw new MailDeliveryException(MailDeliveryException.Failure.CONNECT);
            },
            CALENDAR);

    assertThatThrownBy(
            () -> mail.sendPasswordResetLink("owner@example.test", "https://x.test/r", NOW))
        .isInstanceOf(CredentialMail.CredentialMailException.class)
        .hasMessageNotContaining("owner@example.test")
        .hasCauseInstanceOf(MailDeliveryException.class);
    assertThatThrownBy(() ->
            new SmtpCredentialMail(new SmtpMailPort("", 587, "", "", ""), CALENDAR)
                .sendReplacementConfirmation("owner@example.test", "https://x.test/c", NOW))
        .isInstanceOf(CredentialMail.CredentialMailException.class)
        .hasMessage("Mail transport is not configured");
  }

  /** Speaks just enough ESMTP to advertise AUTH but not STARTTLS, and records every command. */
  private static void serveWithoutStarttls(ServerSocket server, List<String> commands) {
    try (Socket client = server.accept()) {
      client.setSoTimeout(5_000);
      OutputStream out = client.getOutputStream();
      BufferedReader in =
          new BufferedReader(
              new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
      reply(out, "220 fake.test ESMTP");
      for (String line; (line = in.readLine()) != null; ) {
        commands.add(line);
        String verb = line.length() >= 4 ? line.substring(0, 4).toUpperCase(Locale.ROOT) : line;
        switch (verb) {
          case "EHLO" -> reply(out, "250-fake.test\r\n250 AUTH PLAIN LOGIN");
          case "QUIT" -> {
            reply(out, "221 bye");
            return;
          }
          default -> reply(out, "250 OK");
        }
      }
    } catch (java.io.IOException ignored) {
      // The client may close the connection without QUIT.
    }
  }

  private static void reply(OutputStream out, String text) throws java.io.IOException {
    out.write((text + "\r\n").getBytes(StandardCharsets.US_ASCII));
    out.flush();
  }
}
