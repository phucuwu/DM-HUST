package vn.edu.hust.dmhust.modules.accommodation.api.request;

import java.time.Instant;
import java.util.List;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/** T-15 body; the reason is checked by the domain (nonblank, at most 1000 code points). */
public record CorrectionBody(Instant correctedEffectiveAt, String reason) {

  /** The body when it states a time, otherwise 400. */
  public static CorrectionBody required(CorrectionBody body) {
    if (body == null || body.correctedEffectiveAt == null) {
      throw DomainException.validation(
          List.of(new ValidationError("correctedEffectiveAt", "REQUIRED", "Is required.")));
    }
    return body;
  }
}
