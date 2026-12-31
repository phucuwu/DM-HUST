package vn.edu.hust.dmhust.modules.notification.application.delivery;

import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.hust.dmhust.modules.notification.application.delivery.port.EmailText;
import vn.edu.hust.dmhust.modules.notification.application.delivery.port.NoticeEmailText;
import vn.edu.hust.dmhust.modules.notification.domain.ClaimedDelivery;
import vn.edu.hust.dmhust.modules.notification.domain.RetrySchedule;
import vn.edu.hust.dmhust.modules.notification.domain.repository.write.DeliveryWriteRepository.OutcomeUpdate;
import vn.edu.hust.dmhust.platform.mail.MailDeliveryException;
import vn.edu.hust.dmhust.platform.mail.MailDeliveryException.Failure;
import vn.edu.hust.dmhust.platform.mail.MailPort;
import vn.edu.hust.dmhust.platform.mail.OutgoingMail;

/** Renders and sends the email of one claimed delivery. */
final class DeliverySender {

  private static final Logger LOG = LoggerFactory.getLogger(DeliverySender.class);

  private final NoticeEmailText texts;

  DeliverySender(NoticeEmailText texts) {
    this.texts = texts;
  }

  record SendResult(Failure failure, String errorClass) {
    static final SendResult OK = new SendResult(null, null);
    static final SendResult UNEXPECTED_RESULT =
        new SendResult(null, ManageDeliveryHandler.UNEXPECTED);

    boolean succeeded() {
      return errorClass == null;
    }
  }

  /** Sends one email; returns {@link SendResult#OK} when the server accepted it. */
  SendResult send(MailPort.Batch batch, ClaimedDelivery delivery, String address) {
    EmailText text = texts.render(delivery.kind(), delivery.recordRef(), Optional.empty());
    try {
      batch.send(new OutgoingMail(address, text.subject(), text.body()));
      return SendResult.OK;
    } catch (MailDeliveryException failed) {
      return new SendResult(failed.failure(), failed.failure().name());
    } catch (RuntimeException unexpected) {
      // Never log the exception itself: its message may quote the address.
      LOG.warn(
          "Delivery {} failed unexpectedly: {}",
          delivery.deliveryId(),
          unexpected.getClass().getSimpleName());
      return SendResult.UNEXPECTED_RESULT;
    }
  }

  /** One more failed attempt, due again after {@link RetrySchedule#after} or never again. */
  static OutcomeUpdate failedAttempt(ClaimedDelivery delivery, String errorClass, Instant now) {
    return OutcomeUpdate.failed(
        delivery, errorClass, RetrySchedule.after(delivery.attempts() + 1).map(now::plus), now);
  }
}
