package vn.edu.hust.dmhust.modules.notification.application.port.read;

import java.util.List;
import java.util.Set;

/**
 * The producer outcomes 2.08 knows of for one record, read from the notices it keeps (S2-F17 T043,
 * P-08). It names kinds and times only, never a recipient.
 */
public interface RecordOutcomeReadRepository {

  /**
   * The distinct outcome kinds, among {@code kinds}, of the notices whose source is in {@code
   * sources} and whose link target is the record, ordered by kind.
   */
  List<RecordOutcomeRow> outcomes(
      Set<String> sources, String recordType, String recordRef, Set<String> kinds);
}
