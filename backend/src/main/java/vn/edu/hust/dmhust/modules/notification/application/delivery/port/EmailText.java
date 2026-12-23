package vn.edu.hust.dmhust.modules.notification.application.delivery.port;

import java.util.Objects;

/**
 * The subject and plain-text body of one notice email.
 *
 * @param subject the subject line
 * @param body the plain-text body
 */
public record EmailText(String subject, String body) {

  public EmailText {
    Objects.requireNonNull(subject, "subject");
    Objects.requireNonNull(body, "body");
  }
}
