package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.util.List;

/** The committed outcomes of 2.04, for 2.08's feed (009-04). */
public interface ApplicationOutcomeReadRepository {

  /** At most {@code limit} outcomes above {@code position}, ascending. No lock is taken. */
  List<ApplicationOutcomeRow> readAfter(long position, int limit);
}
