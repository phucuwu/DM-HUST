package vn.edu.hust.dmhust.modules.notification.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * A {@code PENDING} email delivery leased to one delivery run (S2-F17 T118). The run records its
 * result only while the row still has {@code version}; a run whose lease ran out and whose row was
 * claimed again records nothing.
 *
 * @param deliveryId the delivery row
 * @param version the row version after the claim
 * @param attempts the attempts made before this one
 * @param recipientAccountId the notice's recipient
 * @param kind the notice kind, which selects the email text
 * @param recordRef the notice's record reference, the text's only variable
 */
public record ClaimedDelivery(
    UUID deliveryId,
    long version,
    int attempts,
    UUID recipientAccountId,
    NoticeKind kind,
    String recordRef) {

  public ClaimedDelivery {
    Objects.requireNonNull(deliveryId, "deliveryId");
    Objects.requireNonNull(recipientAccountId, "recipientAccountId");
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(recordRef, "recordRef");
  }
}
