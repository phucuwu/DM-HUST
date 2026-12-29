package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.time.Instant;
import java.util.UUID;

/** One recorded outcome at its position. */
public record ApplicationOutcomeRow(
    long position,
    UUID eventId,
    String kind,
    UUID studentAccountId,
    String recordType,
    String recordRef,
    Instant recordedAt) {}
