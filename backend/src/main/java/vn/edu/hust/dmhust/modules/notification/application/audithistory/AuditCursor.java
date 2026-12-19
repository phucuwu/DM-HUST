package vn.edu.hust.dmhust.modules.notification.application.audithistory;

import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * The opaque continuation of an audit-history search: the last row already read, in scope or not,
 * by its recorded time and id. Reading goes on with the rows after it in the search order, so an
 * entry recorded between two requests neither repeats nor hides one. A cursor only says where to go
 * on reading; every row it leads to still passes the caller's checks.
 */
record AuditCursor(Instant occurredAt, UUID id) {

  private static final String PREFIX = "v2:";

  String encode() {
    String raw = PREFIX + occurredAt + "|" + id;
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(raw.getBytes(StandardCharsets.US_ASCII));
  }

  /** The boundary of {@code cursor}; {@code null} for the first page. */
  static AuditCursor decode(String cursor) {
    if (cursor == null || cursor.isBlank()) {
      return null;
    }
    try {
      String raw =
          new String(Base64.getUrlDecoder().decode(cursor.trim()), StandardCharsets.US_ASCII);
      if (raw.startsWith(PREFIX)) {
        String[] parts = raw.substring(PREFIX.length()).split("\\|", -1);
        if (parts.length == 2) {
          return new AuditCursor(Instant.parse(parts[0]), UUID.fromString(parts[1]));
        }
      }
    } catch (IllegalArgumentException | DateTimeException e) {
      // falls through to the validation error
    }
    throw DomainException.validation(
        List.of(new ValidationError("cursor", "INVALID_VALUE", "cursor is not valid")));
  }
}
