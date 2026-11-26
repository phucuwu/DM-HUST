package vn.edu.hust.dmhust.modules.student.application.home;

public record HomeResult(
    HomeProfileSummaryResult profile, HomeRoomResult room, HomeNoticeResult adminChangeNotice) {}
