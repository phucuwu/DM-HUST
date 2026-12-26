package vn.edu.hust.dmhust.modules.accommodation.application.residency;

import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StaffAssignmentResult;
import vn.edu.hust.dmhust.modules.accommodation.domain.Clearance;

/** The ended assignment and the clearance its departure opened. */
public record CheckoutResult(StaffAssignmentResult assignment, Clearance clearance) {}
