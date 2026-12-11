package vn.edu.hust.dmhust.modules.application.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * The ranking inputs of one candidate, as a queue calculation retains them (data-model.md, {@code
 * queue_calculation.entries}). There is no position field: a position comes only from {@link
 * QueueOrder}.
 *
 * @param applicationId the application
 * @param revision the application revision the inputs were read from
 * @param score priority points, 0 to 2 (APP-Q02)
 * @param applicationTime the latest student submission or edit time (A-2)
 * @param reference the application reference, {@code APP-yyyy-nnnnnn}
 */
public record QueueEntry(
    UUID applicationId, long revision, int score, Instant applicationTime, String reference) {

  public static final int MAX_SCORE = 2;

  public QueueEntry {
    Objects.requireNonNull(applicationId, "applicationId");
    Objects.requireNonNull(applicationTime, "applicationTime");
    Objects.requireNonNull(reference, "reference");
    if (score < 0 || score > MAX_SCORE) {
      throw new IllegalArgumentException("score must be between 0 and " + MAX_SCORE);
    }
  }
}
