package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * One candidate of the shared queue as the database ranks it (contract r2 §2), without the
 * eligibility snapshot.
 *
 * @param position 1-based position in the whole queue
 */
public record QueueCandidateRow(
    UUID applicationId,
    long revision,
    String reference,
    UUID studentAccountId,
    UUID intakeId,
    LocalDate stayStart,
    LocalDate stayEnd,
    String preferences,
    int score,
    Instant applicationTime,
    int position,
    Instant allocationClosesAt) {}
