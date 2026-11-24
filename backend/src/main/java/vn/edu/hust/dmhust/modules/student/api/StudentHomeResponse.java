package vn.edu.hust.dmhust.modules.student.api;

import java.time.Instant;
import vn.edu.hust.dmhust.modules.student.application.home.query.StudentHomeHandler;

public record StudentHomeResponse(Summary profile, Room room, Notice adminChangeNotice) {
  public record Summary(String studentId, String fullName, String profileStatus) {}

  public record Room(String state) {}

  public record Notice(Instant changedAt) {}

  public static StudentHomeResponse from(StudentHomeHandler.Home result) {
    return new StudentHomeResponse(
        new Summary(
            result.profile().studentId(),
            result.profile().fullName(),
            result.profile().profileStatus()),
        new Room(result.room().state()),
        result.adminChangeNotice() == null
            ? null
            : new Notice(result.adminChangeNotice().changedAt()));
  }
}
