package vn.edu.hust.dmhust.platform.audit;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class TimeOrderedIdsTest {

  /** PostgreSQL compares uuid values as unsigned bytes. */
  private static int compare(UUID a, UUID b) {
    int high = Long.compareUnsigned(a.getMostSignificantBits(), b.getMostSignificantBits());
    return high != 0
        ? high
        : Long.compareUnsigned(a.getLeastSignificantBits(), b.getLeastSignificantBits());
  }

  private static void assertIncreasing(List<UUID> ids) {
    for (int i = 1; i < ids.size(); i++) {
      assertThat(compare(ids.get(i - 1), ids.get(i))).as("id %d", i).isNegative();
    }
  }

  @Test
  @Tag("AC-S1-F03-009-01")
  void idsIncreaseWithinOneMillisecondAndWhenTheClockStepsBack() {
    AtomicLong now = new AtomicLong(1_800_000_000_000L);
    TimeOrderedIds ids = new TimeOrderedIds(now::get, new Random(7));
    List<UUID> made = new ArrayList<>();
    for (int i = 0; i < 10_000; i++) {
      made.add(ids.next());
    }
    now.addAndGet(-5_000);
    made.add(ids.next());
    now.addAndGet(60_000);
    made.add(ids.next());

    assertIncreasing(made);
    assertThat(made)
        .allSatisfy(id -> {
          assertThat(id.version()).isEqualTo(7);
          assertThat(id.variant()).isEqualTo(2);
        });
    assertThat(made.get(0).getMostSignificantBits() >>> 16).isEqualTo(1_800_000_000_000L);
  }

  @Test
  @Tag("AC-S1-F03-009-01")
  void idsFromManyThreadsAreUnique() throws InterruptedException {
    TimeOrderedIds ids = new TimeOrderedIds();
    ConcurrentLinkedQueue<UUID> made = new ConcurrentLinkedQueue<>();
    ExecutorService pool = Executors.newFixedThreadPool(8);
    for (int t = 0; t < 8; t++) {
      pool.execute(() -> {
        for (int i = 0; i < 5_000; i++) {
          made.add(ids.next());
        }
      });
    }
    pool.shutdown();
    assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();
    Set<UUID> unique = new HashSet<>(made);
    assertThat(unique).hasSize(40_000);
  }
}
