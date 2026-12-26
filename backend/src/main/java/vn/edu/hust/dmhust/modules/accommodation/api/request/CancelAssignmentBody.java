package vn.edu.hust.dmhust.modules.accommodation.api.request;

import java.time.Instant;

/** T-8 body; the reason is checked by the domain (nonblank, at most 1000 code points). */
public record CancelAssignmentBody(String reason, Instant effectiveAt) {}
