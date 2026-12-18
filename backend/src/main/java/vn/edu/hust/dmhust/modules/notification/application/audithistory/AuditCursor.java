package vn.edu.hust.dmhust.modules.notification.application.audithistory;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * The opaque continuation of an audit-history search: how many matching rows, in the search order,
 * were already read, whether or not they were in scope. A cursor only says where to go on reading;
 * every row it leads to still passes the caller's checks.
 */
final class AuditCursor {

  private static final String PREFIX = "v1:";

  private AuditCursor() {}

  static String encode(long offset) {
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString((PREFIX + offset).getBytes(StandardCharsets.US_ASCII));
  }

  /** The offset of {@code cursor}; 0 when it is {@code null}. */
  static long decode(String cursor) {
    if (cursor == null || cursor.isBlank()) {
      return 0;
    }
    try {
      String raw =
          new String(Base64.getUrlDecoder().decode(cursor.trim()), StandardCharsets.US_ASCII);
      if (raw.startsWith(PREFIX)) {
        long offset = Long.parseLong(raw.substring(PREFIX.length()));
        if (offset >= 0 && offset <= Integer.MAX_VALUE) {
          return offset;
        }
      }
    } catch (IllegalArgumentException e) {
      // falls through to the validation error; NumberFormatException is one too
    }
    throw DomainException.validation(
        List.of(new ValidationError("cursor", "INVALID_VALUE", "cursor is not valid")));
  }
}
