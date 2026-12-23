package vn.edu.hust.dmhust.platform.mail;

/**
 * Hands one plain-text email to the mail server. An implementation never logs the address or the
 * body.
 */
public interface MailPort {

  /**
   * Sends {@code mail}.
   *
   * @throws MailDeliveryException when the message could not be handed to the mail server, or no
   *     mail server is configured
   */
  void send(OutgoingMail mail);
}
