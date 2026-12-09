package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.util.UUID;

/** One open building assignment, with the building's code for display (AC-S2-F12-008-01). */
public record StaffAssignmentRow(UUID accountId, UUID buildingId, String buildingCode) {}
