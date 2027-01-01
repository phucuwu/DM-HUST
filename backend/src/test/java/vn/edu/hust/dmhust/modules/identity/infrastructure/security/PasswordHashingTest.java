package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Research B1, B3: Argon2id at or above the OWASP minimum, with a dummy hash for timing parity. */
class PasswordHashingTest {

  private static final Pattern ARGON2 =
      Pattern.compile(
          "^\\{argon2}\\$argon2id\\$v=19\\$m=(\\d+),t=(\\d+),p=(\\d+)\\$([^$]+)\\$([^$]+)$");

  private final PasswordHasher hasher = PasswordHashingConfig.defaultHasher();

  @Test
  @Tag("AC-S1-F02-011-06")
  void hashesAreArgon2idAtOrAboveTheOwaspMinimum() {
    String hash = hasher.hash("correct horse battery staple");

    Matcher m = ARGON2.matcher(hash);
    assertThat(m.matches()).as(hash).isTrue();
    assertThat(Integer.parseInt(m.group(1))).as("memory KiB").isGreaterThanOrEqualTo(19_456);
    assertThat(Integer.parseInt(m.group(2))).as("iterations").isGreaterThanOrEqualTo(2);
    assertThat(Integer.parseInt(m.group(3))).as("parallelism").isGreaterThanOrEqualTo(1);
    assertThat(Base64.getDecoder().decode(m.group(4))).as("salt").hasSize(16);
    assertThat(Base64.getDecoder().decode(m.group(5))).as("hash").hasSize(32);
  }

  @Test
  @Tag("AC-S1-F02-011-06")
  void theSamePasswordHashesDifferentlyAndVerifies() {
    String a = hasher.hash("correct horse battery staple");
    String b = hasher.hash("correct horse battery staple");
    assertThat(a).isNotEqualTo(b).doesNotContain("correct horse");
    assertThat(hasher.matches("correct horse battery staple", a)).isTrue();
    assertThat(hasher.matches("correct horse battery stapl", a)).isFalse();
  }

  @Test
  @Tag("AC-S1-F02-011-06")
  void theDummyHashNeverMatches() {
    for (String input :
        new String[] {"", "password", "correct horse battery staple", "x".repeat(64)}) {
      assertThat(hasher.matchesDummy(input)).as(input).isFalse();
    }
  }

  @Test
  void parametersBelowTheMinimumAreRefusedAtStartup() {
    org.assertj.core.api.Assertions.assertThatThrownBy(() -> new PasswordHasher(16_384, 2, 1))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("19456");
  }

  @Test
  void aSmallHeapRunsOneHashAtATimeHoweverManyProcessorsItShows() {
    assertThat(slots(8, 256)).as("512 MB container at 50%").isEqualTo(1);
    assertThat(slots(8, 358)).as("512 MB container at 70%").isEqualTo(1);
    assertThat(slots(1, 256)).isEqualTo(1);
    assertThat(slots(64, 16)).as("never zero").isEqualTo(1);
  }

  @Test
  void aHeapWithRoomRunsOneHashPerProcessor() {
    assertThat(slots(2, 1_280)).as("2.5 GB container at 50%").isEqualTo(2);
    assertThat(slots(12, 4_096)).as("development machine with 16 GB").isEqualTo(12);
    assertThat(slots(8, Long.MAX_VALUE >> 20)).as("no heap limit").isEqualTo(8);
  }

  @Test
  void strongerHashesTakeMoreOfTheHeapSoFewerRunAtOnce() {
    int minimum = PasswordHasher.MIN_MEMORY_KIB;
    long heap = 1_024L << 20;
    assertThat(PasswordHashingConfig.defaultSlots(8, heap, 2 * minimum))
        .isEqualTo(PasswordHashingConfig.defaultSlots(8, heap, minimum) / 2);
  }

  private static int slots(int processors, long heapMib) {
    return PasswordHashingConfig.defaultSlots(
        processors, heapMib << 20, PasswordHasher.MIN_MEMORY_KIB);
  }
}
