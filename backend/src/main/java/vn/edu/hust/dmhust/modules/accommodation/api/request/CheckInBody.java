package vn.edu.hust.dmhust.modules.accommodation.api.request;

import java.time.Instant;

/** T-5 body; without {@code effectiveAt} the arrival is now. */
public record CheckInBody(Instant effectiveAt) {}
