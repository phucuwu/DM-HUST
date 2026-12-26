package vn.edu.hust.dmhust.modules.accommodation.api.request;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/** T-2 body. The stay comes from the application, never from the request. */
public record AllocateRoomBody(UUID roomId, UUID applicationId, Long applicationRevision) {

  /** The body when every field is present, otherwise 400 naming each missing one. */
  public static AllocateRoomBody required(AllocateRoomBody body) {
    AllocateRoomBody given = body == null ? new AllocateRoomBody(null, null, null) : body;
    List<ValidationError> missing = new ArrayList<>();
    check(given.roomId, "roomId", missing);
    check(given.applicationId, "applicationId", missing);
    check(given.applicationRevision, "applicationRevision", missing);
    if (!missing.isEmpty()) {
      throw DomainException.validation(missing);
    }
    return given;
  }

  private static void check(Object value, String field, List<ValidationError> missing) {
    if (value == null) {
      missing.add(new ValidationError(field, "REQUIRED", "Is required."));
    }
  }
}
