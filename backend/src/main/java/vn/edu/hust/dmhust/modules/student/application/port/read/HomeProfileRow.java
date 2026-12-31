package vn.edu.hust.dmhust.modules.student.application.port.read;

import java.time.Instant;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;

public record HomeProfileRow(
    String studentId, String fullName, ProfileStatus profileStatus, Instant historyLastViewedAt) {}
