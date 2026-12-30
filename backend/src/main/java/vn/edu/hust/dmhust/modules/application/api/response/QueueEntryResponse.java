package vn.edu.hust.dmhust.modules.application.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue.RankedCandidate;

/**
 * One queue entry (http-api.md, "Queue DTOs (S5)", frozen 2026-12-20). No student name, code or
 * profile data (contract r2 §2, "Privacy").
 */
@Schema(name = "QueueEntry", description = "One candidate of the shared ranked queue.")
public record QueueEntryResponse(
    int position,
    UUID applicationId,
    String reference,
    long revision,
    UUID intakeId,
    int score,
    Instant applicationTime,
    LocalDate stayStart,
    LocalDate stayEnd,
    String preferences,
    Instant allocationClosesAt,
    String blocked) {

  // TRACE: US-S2-F13-006 AC-S2-F13-006-01
  // TRACE: US-S2-F13-009 AC-S2-F13-009-02
  public static QueueEntryResponse from(RankedCandidate c) {
    return new QueueEntryResponse(
        c.position(),
        c.applicationId(),
        c.reference(),
        c.revision(),
        c.intakeId(),
        c.score(),
        c.applicationTime(),
        c.stayStart(),
        c.stayEnd(),
        c.preferences(),
        c.allocationClosesAt(),
        c.blocked().map(Enum::name).orElse(null));
  }
}
