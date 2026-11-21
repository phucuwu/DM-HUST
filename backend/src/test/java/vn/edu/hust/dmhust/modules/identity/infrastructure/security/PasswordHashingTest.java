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
}
