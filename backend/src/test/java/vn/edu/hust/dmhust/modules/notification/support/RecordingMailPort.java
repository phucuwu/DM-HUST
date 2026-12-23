package vn.edu.hust.dmhust.modules.notification.support;

import java.util.ArrayList;
import java.util.List;
import vn.edu.hust.dmhust.platform.mail.MailDeliveryException;
import vn.edu.hust.dmhust.platform.mail.MailDeliveryException.Failure;
import vn.edu.hust.dmhust.platform.mail.MailPort;
import vn.edu.hust.dmhust.platform.mail.OutgoingMail;

/**
 * Test-scope {@link MailPort} (S2-F17 T106): records every email instead of sending it, and fails
 * the next sends on demand. Never in a production profile.
 */
public class RecordingMailPort implements MailPort {

  private final List<OutgoingMail> sent = new ArrayList<>();
  private int failures;
  private Runnable afterSend = () -> {};

  @Override
  public synchronized void send(OutgoingMail mail) {
    if (failures > 0) {
      failures--;
      throw new MailDeliveryException(Failure.CONNECT);
    }
    sent.add(mail);
    afterSend.run();
  }

  /** Runs {@code hook} after every accepted send, for example to move a test clock. */
  public synchronized void afterEachSend(Runnable hook) {
    afterSend = hook;
  }

  /** Makes the next {@code n} sends throw {@link MailDeliveryException} of class CONNECT. */
  public synchronized void failNext(int n) {
    failures = n;
  }

  /** Every email sent since the last {@link #reset()}, oldest first. */
  public synchronized List<OutgoingMail> sent() {
    return List.copyOf(sent);
  }

  /** The emails sent to {@code address}, oldest first. */
  public synchronized List<OutgoingMail> sentTo(String address) {
    return sent.stream().filter(mail -> mail.to().equalsIgnoreCase(address)).toList();
  }

  public synchronized void reset() {
    sent.clear();
    failures = 0;
    afterSend = () -> {};
  }
}
