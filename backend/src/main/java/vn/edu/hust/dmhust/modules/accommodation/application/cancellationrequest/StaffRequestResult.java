package vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest;

import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffRequestRow;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StudentLabel;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;

/** A cancellation request with its room and student labels, for staff. */
public record StaffRequestResult(StaffRequestRow row, RoomLabel room, StudentLabel student) {}
