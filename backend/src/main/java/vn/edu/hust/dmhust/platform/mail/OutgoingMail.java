package vn.edu.hust.dmhust.platform.mail;

import java.util.Objects;

/**
 * One plain-text email: recipient address, subject and UTF-8 body.
 *
 * @param to the recipient address; never blank
 * @param subject the subject line
 * @param body the plain-text body
 */
public record OutgoingMail(String to, String subject, String body) {

  public OutgoingMail {
    if (to == null || to.isBlank()) {
      throw new IllegalArgumentException("An email needs a recipient address");
    }
    to = to.strip();
    subject = Objects.requireNonNull(subject, "subject");
    body = Objects.requireNonNull(body, "body");
  }

  /** Never prints the address or the body, which may hold a credential. */
  @Override
  public String toString() {
    return "OutgoingMail[to=<hidden>, subject=<hidden>, body=<hidden>]";
  }
}
