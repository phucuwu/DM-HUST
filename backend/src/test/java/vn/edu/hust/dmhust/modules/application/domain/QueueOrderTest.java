package vn.edu.hust.dmhust.modules.application.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** S2-F13 T009: the one queue order (APP-Q02, BR-S2-APP-01). */
class QueueOrderTest {

  private static final Instant T0 = Instant.parse("2026-12-01T01:00:00Z");

  private static QueueEntry entry(String reference, int score, Instant time) {
    return new QueueEntry(UUID.randomUUID(), 1, score, time, reference);
  }

  private static List<String> references(List<QueueEntry> entries) {
    return entries.stream().map(QueueEntry::reference).toList();
  }

  @Test
  @Tag("AC-S2-F13-006-01")
  void higherScoreComesFirst() {
    List<QueueEntry> ranked =
        QueueOrder.rank(
            List.of(
                entry("APP-2026-000001", 0, T0),
                entry("APP-2026-000002", 2, T0.plusSeconds(60)),
                entry("APP-2026-000003", 1, T0.plusSeconds(30))));

    assertThat(references(ranked))
        .containsExactly("APP-2026-000002", "APP-2026-000003", "APP-2026-000001");
  }

  @Test
  @Tag("AC-S2-F13-006-01")
  void equalScoresGoByEarlierApplicationTime() {
    List<QueueEntry> ranked =
        QueueOrder.rank(
            List.of(
                entry("APP-2026-000001", 1, T0.plusSeconds(1)), entry("APP-2026-000002", 1, T0)));

    assertThat(references(ranked)).containsExactly("APP-2026-000002", "APP-2026-000001");
  }

  @Test
  @Tag("AC-S2-F13-006-01")
  void equalTimesGoByLowerReference() {
    List<QueueEntry> ranked =
        QueueOrder.rank(
            List.of(
                entry("APP-2026-000010", 1, T0),
                entry("APP-2026-000009", 1, T0),
                entry("APP-2027-000001", 1, T0)));

    assertThat(references(ranked))
        .containsExactly("APP-2026-000009", "APP-2026-000010", "APP-2027-000001");
  }

  @Test
  @Tag("AC-S2-F13-006-05")
  void anyInputOrderGivesTheSameRanking() {
    List<QueueEntry> entries = new ArrayList<>();
    for (int i = 1; i <= 40; i++) {
      entries.add(entry("APP-2026-%06d".formatted(i), i % 3, T0.plusSeconds(i % 7)));
    }
    List<QueueEntry> expected = QueueOrder.rank(entries);
    Random random = new Random(13);
    for (int round = 0; round < 50; round++) {
      List<QueueEntry> shuffled = new ArrayList<>(entries);
      Collections.shuffle(shuffled, random);
      assertThat(QueueOrder.rank(shuffled)).containsExactlyElementsOf(expected);
    }
  }

  @Test
  @Tag("AC-S2-F13-006-05")
  void rankingTheRetainedEntriesReproducesTheirOrder() {
    List<QueueEntry> retained =
        QueueOrder.rank(
            List.of(
                entry("APP-2026-000004", 0, T0),
                entry("APP-2026-000003", 2, T0.plusSeconds(5)),
                entry("APP-2026-000002", 2, T0.plusSeconds(5)),
                entry("APP-2026-000001", 1, T0.minusSeconds(5))));

    assertThat(QueueOrder.rank(retained)).containsExactlyElementsOf(retained);
    assertThat(QueueOrder.rank(retained.reversed())).containsExactlyElementsOf(retained);
  }

  @Test
  void anEntryKeepsItsInputsAndRefusesAScoreOutsideZeroToTwo() {
    assertThatThrownBy(() -> entry("APP-2026-000001", 3, T0))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> entry("APP-2026-000001", -1, T0))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(QueueEntry.class.getRecordComponents())
        .extracting(c -> c.getName())
        .containsExactly("applicationId", "revision", "score", "applicationTime", "reference");
  }
}
