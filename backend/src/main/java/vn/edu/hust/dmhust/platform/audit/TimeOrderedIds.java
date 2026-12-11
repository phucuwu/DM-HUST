package vn.edu.hust.dmhust.platform.audit;

import java.security.SecureRandom;
import java.util.Random;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Audit row ids in creation order (UUID version 7, RFC 9562). The first 48 bits are Unix
 * milliseconds and the next 12 bits a counter, so each id is greater than the one before it in
 * PostgreSQL's uuid order, even within one millisecond or when the clock steps back. Rows with the
 * same {@code occurred_at} therefore list in the order they were written.
 */
// TRACE: US-S1-F03-009 AC-S1-F03-009-01
final class TimeOrderedIds {

  private static final int COUNTER_MAX = 0xFFF;

  private final LongSupplier millis;
  private final Random random;
  private long lastMillis = -1;
  private int counter;

  TimeOrderedIds() {
    this(System::currentTimeMillis, new SecureRandom());
  }

  TimeOrderedIds(LongSupplier millis, Random random) {
    this.millis = millis;
    this.random = random;
  }

  // TRACE: US-S1-F03-009 AC-S1-F03-009-01
  synchronized UUID next() {
    long now = millis.getAsLong();
    if (now > lastMillis) {
      lastMillis = now;
      // Start in the lower half so a busy millisecond has room to count up.
      counter = random.nextInt(COUNTER_MAX / 2);
    } else if (counter < COUNTER_MAX) {
      counter++;
    } else {
      lastMillis++;
      counter = 0;
    }
    long high = (lastMillis & 0xFFFF_FFFF_FFFFL) << 16 | 0x7000L | counter;
    long low = random.nextLong() & 0x3FFF_FFFF_FFFF_FFFFL | 0x8000_0000_0000_0000L;
    return new UUID(high, low);
  }
}
