package vn.edu.hust.dmhust.modules.accommodation.application.clearance;

import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ClearanceReviewItemRow;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StudentLabel;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;

/** A review item with its room and student labels, for staff. */
public record ClearanceReviewItemResult(
    ClearanceReviewItemRow row, RoomLabel room, StudentLabel student) {}
