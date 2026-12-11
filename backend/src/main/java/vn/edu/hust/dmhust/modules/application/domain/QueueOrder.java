package vn.edu.hust.dmhust.modules.application.domain;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * The one queue order (APP-Q02, BR-S2-APP-01): score descending, then application time ascending,
 * then reference ascending. References are issued in ascending order, so the order is total and the
 * same inputs always give the same ranking.
 */
public final class QueueOrder {

  public static final Comparator<QueueEntry> ORDER =
      Comparator.comparingInt(QueueEntry::score)
          .reversed()
          .thenComparing(QueueEntry::applicationTime)
          .thenComparing(QueueEntry::reference);

  private QueueOrder() {}

  /** The entries in queue order, as an unmodifiable list. */
  // TRACE: US-S2-F13-006 AC-S2-F13-006-01 AC-S2-F13-006-05
  public static List<QueueEntry> rank(Collection<QueueEntry> entries) {
    return entries.stream().sorted(ORDER).toList();
  }
}
