package vn.edu.hust.dmhust.modules.accommodation.api.request;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/** T-6 body; the reason is checked by the domain (nonblank, at most 1000 code points). */
public record TransferBody(
    UUID targetRoomId, Instant effectiveAt, String reason, LocalDate revisedExpectedEndDate) {

  /** The body when it names a target room, otherwise 400. */
  public static TransferBody required(TransferBody body) {
    if (body == null || body.targetRoomId == null) {
      throw DomainException.validation(
          List.of(new ValidationError("targetRoomId", "REQUIRED", "Is required.")));
    }
    return body;
  }
}
