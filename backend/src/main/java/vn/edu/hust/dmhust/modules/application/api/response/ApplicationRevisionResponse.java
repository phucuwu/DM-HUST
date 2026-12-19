package vn.edu.hust.dmhust.modules.application.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import vn.edu.hust.dmhust.modules.application.application.port.read.ApplicationRevisionRow;

/** What the student submitted at one revision (http-api.md, "Staff DTOs (S4)"). */
@Schema(name = "ApplicationRevision")
public record ApplicationRevisionResponse(
    long revision,
    Instant changedAt,
    LocalDate stayStart,
    LocalDate stayEnd,
    String preferences,
    boolean claimsDisability,
    boolean claimsHardship) {

  static ApplicationRevisionResponse from(ApplicationRevisionRow r) {
    return new ApplicationRevisionResponse(
        r.revision(),
        r.changedAt(),
        r.stayStart(),
        r.stayEnd(),
        r.preferences(),
        r.claimsDisability(),
        r.claimsHardship());
  }
}
