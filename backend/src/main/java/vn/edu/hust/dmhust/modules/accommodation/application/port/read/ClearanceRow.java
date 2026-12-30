package vn.edu.hust.dmhust.modules.accommodation.application.port.read;

import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.Clearance;

/** A clearance with the room the student left and whose stay it was. */
public record ClearanceRow(Clearance clearance, UUID roomId, UUID studentAccountId) {}
