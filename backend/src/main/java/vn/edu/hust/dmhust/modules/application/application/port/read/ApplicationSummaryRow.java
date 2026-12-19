package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One application in the staff list (US-S2-F13-005). */
public record ApplicationSummaryRow(
    UUID id,
    String reference,
    UUID intakeId,
    String intakeName,
    UUID studentAccountId,
    String studentId,
    String studentName,
    String status,
    boolean allocated,
    LocalDate stayStart,
    LocalDate stayEnd,
    boolean claimsDisability,
    boolean claimsHardship,
    Instant submittedAt,
    Instant applicationTime,
    long revision) {}
