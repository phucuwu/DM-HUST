package vn.edu.hust.dmhust.modules.student.contract;

import java.time.Instant;
import java.util.UUID;

/**
 * Told when a student's supporting files change: a file was added to a slot, replaced or removed
 * (S2-F12 contract C-02; AC-S2-F13-005-04). Another module implements it and student calls every
 * implementation, so student never depends on that module.
 *
 * <p>The call runs inside the change's transaction, after student has locked the {@code student}
 * row {@code FOR UPDATE} and stored the change, so {@link ProfileEvidence#asOf} already sees it. An
 * implementation may lock only rows that come after {@code student} in the global order. An
 * exception rolls the change back.
 */
public interface ProfileEvidenceChanged {

  /** The current file of {@code slot} changed for {@code accountId}, at {@code at}. */
  void changed(UUID accountId, String slot, Instant at);
}
