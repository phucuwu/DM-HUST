package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.time.Instant;
import java.time.LocalDate;

/** What the student submitted at one revision. */
public record ApplicationRevisionRow(
    long revision,
    Instant changedAt,
    LocalDate stayStart,
    LocalDate stayEnd,
    String preferences,
    boolean claimsDisability,
    boolean claimsHardship) {}
