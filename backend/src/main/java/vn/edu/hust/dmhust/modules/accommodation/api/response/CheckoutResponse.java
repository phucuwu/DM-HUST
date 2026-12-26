package vn.edu.hust.dmhust.modules.accommodation.api.response;

import vn.edu.hust.dmhust.modules.accommodation.application.residency.CheckoutResult;

/** T-7 answer. */
public record CheckoutResponse(RoomAssignmentResponse assignment, ClearanceResponse clearance) {

  public static CheckoutResponse from(CheckoutResult result) {
    return new CheckoutResponse(
        RoomAssignmentResponse.from(result.assignment()),
        ClearanceResponse.from(result.clearance()));
  }
}
