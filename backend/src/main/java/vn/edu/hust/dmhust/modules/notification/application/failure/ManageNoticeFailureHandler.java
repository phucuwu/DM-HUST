package vn.edu.hust.dmhust.modules.notification.application.failure;

import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.notification.application.port.read.DeliveryReadRepository;
import vn.edu.hust.dmhust.modules.notification.domain.DeliveryStatus;
import vn.edu.hust.dmhust.modules.notification.domain.repository.write.DeliveryWriteRepository;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Retries a failure-queue entry (S2-F17 T126; http-api §4): the same delivery of the same notice,
 * never a new notice. Only a {@code FAILED} delivery is queued again; the next delivery run makes
 * one attempt, and a failure puts it back in the queue with no further automatic attempt (record 19
 * Q-10). The row lock makes two concurrent retries queue it once.
 */
@Service
public class ManageNoticeFailureHandler {

  private final DeliveryReadRepository reads;
  private final DeliveryWriteRepository writes;
  private final NoticeFailureAccess access;
  private final Clock clock;

  public ManageNoticeFailureHandler(
      DeliveryReadRepository reads,
      DeliveryWriteRepository writes,
      NoticeFailureAccess access,
      Clock clock) {
    this.reads = reads;
    this.writes = writes;
    this.access = access;
    this.clock = clock;
  }

  /**
   * @return the delivery's status after the call: {@code PENDING} when it was queued again, else
   *     its unchanged status
   * @throws DomainException 404 when the delivery does not exist, belongs to a team the caller does
   *     not manage, or is out of the caller's scope
   */
  // TRACE: US-S2-F17-005 AC-S2-F17-005-03 AC-S2-F17-005-04
  @Transactional
  public DeliveryStatus retry(UUID deliveryId) {
    access.requireAny();
    reads.find(deliveryId).filter(access::mayHandle).orElseThrow(DomainException::notFound);
    return writes
        .requeueIfFailed(deliveryId, clock.instant())
        .orElseThrow(DomainException::notFound);
  }
}
