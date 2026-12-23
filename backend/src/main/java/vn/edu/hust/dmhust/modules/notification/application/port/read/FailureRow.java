package vn.edu.hust.dmhust.modules.notification.application.port.read;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.notification.domain.DeliveryStatus;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeKind;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.modules.notification.domain.OwningTeam;

/**
 * A {@code FAILED} email delivery in its owning team's queue (S2-F17 T124, data model §1.5). It
 * carries no address and no server message: only the coarse failure class.
 *
 * @param deliveryId the delivery row, which is the queue entry's id
 * @param noticeKind the notice's kind
 * @param recordType the notice's record type
 * @param recordRef the notice's record reference
 * @param source the producer of the notice; for ACCOMMODATION entries, the scope check's domain
 * @param team the owning team
 * @param status the delivery's status; {@code FAILED} in a queue listing
 * @param attempts the attempts made
 * @param lastErrorClass the failure class of the last attempt
 * @param failedAt when the delivery became {@code FAILED}
 */
public record FailureRow(
    UUID deliveryId,
    NoticeKind noticeKind,
    String recordType,
    String recordRef,
    NoticeSource source,
    OwningTeam team,
    DeliveryStatus status,
    int attempts,
    String lastErrorClass,
    Instant failedAt) {

  public FailureRow {
    Objects.requireNonNull(deliveryId, "deliveryId");
    Objects.requireNonNull(noticeKind, "noticeKind");
    Objects.requireNonNull(source, "source");
    Objects.requireNonNull(team, "team");
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(failedAt, "failedAt");
  }
}
