package vn.edu.hust.dmhust.modules.finance.domain;

import java.time.Instant;
import java.util.*;

/**
 * Technical replay identity; the caller supplies its canonical payload digest after authorization.
 */
// TRACE: US-S2-F15-006 AC-S2-F15-006-05
public record FinanceRequest(
    UUID actor,
    String operation,
    String resourceKey,
    UUID requestId,
    String payloadSha256,
    Instant createdAt) {
  public FinanceRequest {
    Objects.requireNonNull(actor);
    Objects.requireNonNull(requestId);
    Objects.requireNonNull(createdAt);
    if (operation.isBlank()
        || operation.codePointCount(0, operation.length()) > 128
        || resourceKey.isBlank()
        || resourceKey.codePointCount(0, resourceKey.length()) > 128
        || !payloadSha256.matches("[0-9a-f]{64}")
        || createdAt.getNano() % 1000 != 0)
      throw new IllegalArgumentException("Invalid Finance request identity");
  }
}
