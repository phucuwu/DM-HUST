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
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.util.ReflectionTestUtils;
import vn.edu.hust.dmhust.modules.identity.application.account.port.CredentialMail;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/** The SMTP adapter never sends a temporary password before TLS (AC-S2-F12-003-02). */
class SmtpCredentialMailTest {

  private static final Instant NOW = Instant.parse("2026-12-10T02:00:00Z");

  @Test
  @Tag("AC-S2-F12-003-02")
  void aServerWithoutStarttlsReceivesNoCredentialsAndNoMessage() throws Exception {
    List<String> commands = new CopyOnWriteArrayList<>();
    try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
      Thread fake =
          Thread.ofPlatform().daemon().start(() -> serveWithoutStarttls(server, commands));
      SmtpCredentialMail mail =
          new SmtpCredentialMail(
              server.getInetAddress().getHostAddress(),
              server.getLocalPort(),
              "sender@example.test",
              "synthetic-app-password",
              "DMS <sender@example.test>",
              new BusinessCalendar(Clock.fixed(NOW, ZoneOffset.UTC)));

      assertThatThrownBy(() ->
              mail.sendTemporaryPassword(
                  "owner@example.test", "Temp-Secret-123", NOW.plusSeconds(3600)))
          .isInstanceOf(CredentialMail.CredentialMailException.class);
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
  @Tag("AC-S2-F12-003-02")
  void tlsIsRequiredAndTheServerIdentityIsChecked() {
    SmtpCredentialMail mail =
        new SmtpCredentialMail(
            "smtp.example.test",
            587,
            "sender@example.test",
            "synthetic-app-password",
            "DMS <sender@example.test>",
            new BusinessCalendar(Clock.fixed(NOW, ZoneOffset.UTC)));

    JavaMailSenderImpl sender = (JavaMailSenderImpl) ReflectionTestUtils.getField(mail, "sender");

    assertThat(sender).isNotNull();
    assertThat(sender.getJavaMailProperties())
        .containsEntry("mail.smtp.starttls.enable", "true")
        .containsEntry("mail.smtp.starttls.required", "true")
        .containsEntry("mail.smtp.ssl.checkserveridentity", "true");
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
