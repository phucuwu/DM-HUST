package vn.edu.hust.dmhust.modules.application.domain;

/** What made the queue change when a calculation was retained (data-model.md). */
public enum QueueTrigger {
  /** The first ranking of an intake (006-02). */
  INITIAL_RANKING,
  /** An upheld appeal put a candidate in the queue (008-06). */
  APPEAL_UPHELD,
  /** An approval put a candidate in the queue. */
  REVIEW_DECISION
}
