package vn.edu.hust.dmhust.modules.notification.application.port.read;

import java.time.Instant;

/**
 * One outcome kind that 2.08 holds a notice of for a record, with the earliest recorded time of
 * that kind (S2-F17 T043, P-08).
 */
public record RecordOutcomeRow(String kind, Instant firstRecordedAt) {}
