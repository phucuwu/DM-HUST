package vn.edu.hust.dmhust.modules.accommodation.api.request;

import java.time.Instant;

/** T-7 body; a departure before the expected end date needs a reason. */
public record CheckoutBody(Instant effectiveAt, String reason) {}
