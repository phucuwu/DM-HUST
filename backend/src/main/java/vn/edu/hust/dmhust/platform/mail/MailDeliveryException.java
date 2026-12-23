package vn.edu.hust.dmhust.platform.mail;

import java.util.Objects;

/**
 * An email was not handed to the mail server. It carries only a short {@link Failure} class: never
 * the address, and never the server's own message or exception, which may quote the address.
 */
public final class MailDeliveryException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /** Why a send failed, coarse enough to store and show without personal data. */
  public enum Failure {
    /** No mail server or no sender address is configured; nothing was attempted. */
    NOT_CONFIGURED,
    /** The connection to the mail server failed or broke (including a refused STARTTLS). */
    CONNECT,
    /** The mail server did not answer in time. */
    TIMEOUT,
    /** The mail server refused the configured username and password. */
    AUTH,
    /** The message could not be built, for example a malformed address. */
    INVALID,
    /**
     * The mail server answered with a temporary refusal (an SMTP 4xx reply, for example "421" or
     * "4.7.0 Try again later"); the same message may be accepted later.
     */
    TEMPORARY,
    /** The mail server was reached and refused the message or a recipient. */
    REJECTED
  }

  private final Failure failure;

  public MailDeliveryException(Failure failure) {
    super("Mail delivery failed: " + Objects.requireNonNull(failure, "failure").name());
    this.failure = failure;
  }

  public Failure failure() {
    return failure;
  }
}
