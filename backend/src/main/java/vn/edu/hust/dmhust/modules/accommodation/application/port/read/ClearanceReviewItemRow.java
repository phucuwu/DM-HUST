package vn.edu.hust.dmhust.modules.accommodation.application.port.read;

import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.ClearanceReviewItem;

/** A review item with the stay, the room the student left and whose stay it was. */
public record ClearanceReviewItemRow(
    ClearanceReviewItem item, UUID stayId, UUID roomId, UUID studentAccountId) {}
