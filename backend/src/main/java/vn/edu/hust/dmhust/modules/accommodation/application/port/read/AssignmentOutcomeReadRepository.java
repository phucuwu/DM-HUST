package vn.edu.hust.dmhust.modules.accommodation.application.port.read;

import java.util.List;

/** The committed outcomes of 2.05 ({@code assignment_outcome}), for 2.08's feed (009-04). */
public interface AssignmentOutcomeReadRepository {

  /**
   * At most {@code limit} outcomes of every type with a sequence above {@code sequence}, ascending.
   * A plain snapshot read: no lock is taken, so a command holding the sequence row is not waited
   * for.
   */
  List<AssignmentOutcomeRow> readAfter(long sequence, int limit);
}
