package vn.edu.hust.dmhust.modules.student.api.response;

import vn.edu.hust.dmhust.modules.student.application.home.HomeResult;

public record StudentHomeResponse(
    HomeProfileSummaryResponse profile,
    HomeRoomResponse room,
    HomeAdminChangeNoticeResponse adminChangeNotice) {

  public static StudentHomeResponse from(HomeResult result) {
    return new StudentHomeResponse(
        new HomeProfileSummaryResponse(
            result.profile().studentId(),
            result.profile().fullName(),
            result.profile().profileStatus()),
        new HomeRoomResponse(result.room().state()),
        result.adminChangeNotice() == null
            ? null
            : new HomeAdminChangeNoticeResponse(result.adminChangeNotice().changedAt()));
  }
}
