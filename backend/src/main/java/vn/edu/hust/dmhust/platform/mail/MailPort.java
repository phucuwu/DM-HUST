package vn.edu.hust.dmhust.platform.mail;

/**
 * Hands plain-text emails to the mail server. An implementation never logs the address or the body.
 */
public interface MailPort {

  /**
   * Sends {@code mail}.
   *
   * @throws MailDeliveryException when the message could not be handed to the mail server, or no
   *     mail server is configured
   */
  void send(OutgoingMail mail);

  /**
   * Opens a short-lived session for sending a batch of messages. Implementations that maintain a
   * network connection may reuse it across calls within the batch and reconnect after connection
   * errors.
   */
  default Batch openBatch() {
    return this::send;
  }

  /**
   * A single-threaded sending session scoped to one batch. Always close it in try-with-resources.
   */
  interface Batch extends AutoCloseable {

    /**
     * Sends {@code mail} through this batch session.
     *
     * @throws MailDeliveryException when the message could not be handed to the mail server, or no
     *     mail server is configured
     */
    void send(OutgoingMail mail);

    @Override
    default void close() {}
  }
}
