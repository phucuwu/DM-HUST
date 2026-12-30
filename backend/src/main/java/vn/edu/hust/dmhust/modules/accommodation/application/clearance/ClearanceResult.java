package vn.edu.hust.dmhust.modules.accommodation.application.clearance;

import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ClearanceRow;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StudentLabel;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;

/** A clearance with its room and student labels, for staff. */
public record ClearanceResult(ClearanceRow row, RoomLabel room, StudentLabel student) {}
