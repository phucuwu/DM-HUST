package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * One of the student's own applications with its latest review and appeal (003-01). Review and
 * appeal fields are {@code null} when there is none.
 */
public record OwnApplicationRow(
    UUID id,
    String reference,
    UUID intakeId,
    String intakeName,
    String status,
    boolean allocated,
    LocalDate stayStart,
    LocalDate stayEnd,
    String preferences,
    boolean claimsDisability,
    boolean claimsHardship,
    Instant submittedAt,
    Instant applicationTime,
    long revision,
    Instant withdrawnAt,
    String withdrawalReason,
    String decision,
    String decisionReason,
    Integer score,
    Instant decidedAt,
    Instant appealOpenUntil,
    String appealStatus,
    Instant appealFiledAt,
    String appealDecisionNote,
    Instant appealDecidedAt) {}
