package vn.edu.hust.dmhust.modules.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** BQ-27a password policy: 8 to 64 characters, not on the common-password list, nothing else. */
class PasswordPolicyTest {

  private static final PasswordPolicy POLICY = PasswordPolicy.withBundledList();

  @Test
  @Tag("AC-S1-F02-010-03")
  @Tag("AC-S1-F02-012-03")
  void lengthMustBeBetweenEightAndSixtyFourCharacters() {
    assertThat(POLICY.violations("kq7zvbm")).containsExactly(PasswordPolicy.Violation.TOO_SHORT);
    assertThat(POLICY.violations("kq7zvbmw")).isEmpty();
    assertThat(POLICY.violations("k".repeat(63) + "q")).isEmpty();
    assertThat(POLICY.violations("k".repeat(64) + "q"))
        .containsExactly(PasswordPolicy.Violation.TOO_LONG);
  }

  @Test
  @Tag("AC-S1-F02-010-03")
  @Tag("AC-S1-F02-012-03")
  void aCommonPasswordIsRejectedWhateverItsCase() {
    assertThat(POLICY.violations("password")).containsExactly(PasswordPolicy.Violation.COMMON);
    assertThat(POLICY.violations("PassWord")).containsExactly(PasswordPolicy.Violation.COMMON);
    assertThat(POLICY.violations("12345678")).containsExactly(PasswordPolicy.Violation.COMMON);
  }

  @Test
  @Tag("AC-S1-F02-010-03")
  @Tag("AC-S1-F02-012-03")
  void theListIsComparedAfterUnicodeNormalisation() {
    String composed = Normalizer.normalize("Mậtkhẩu99", Normalizer.Form.NFC);
    String decomposed = Normalizer.normalize("MẬTKHẨU99", Normalizer.Form.NFD);
    assertThat(decomposed).isNotEqualTo(Normalizer.normalize(decomposed, Normalizer.Form.NFC));

    PasswordPolicy policy = new PasswordPolicy(Set.of(composed));
    assertThat(policy.violations(decomposed)).containsExactly(PasswordPolicy.Violation.COMMON);
  }

  @Test
  @Tag("AC-S1-F02-010-03")
  void noCharacterClassIsRequired() {
    String lowerCaseOnly = "hieuvanq";
    assertThat(POLICY.isCommon(lowerCaseOnly)).as("guard: not on the list").isFalse();
    assertThat(POLICY.violations(lowerCaseOnly)).isEmpty();
  }

  @Test
  @Tag("AC-S1-F02-010-03")
  void sixtyFourVietnameseCharactersAreAcceptedBeyondSeventyTwoBytes() {
    String vietnamese = "ạ".repeat(64);
    assertThat(vietnamese.getBytes(StandardCharsets.UTF_8).length).isGreaterThan(72);
    assertThat(POLICY.violations(vietnamese)).isEmpty();
    // Length counts characters as typed, not UTF-16 units or bytes.
    assertThat(POLICY.violations(Normalizer.normalize(vietnamese, Normalizer.Form.NFD))).isEmpty();
  }

  @Test
  void theBundledListHasAtLeastTenThousandEntries() {
    assertThat(POLICY.listSize()).isGreaterThanOrEqualTo(10_000);
  }
}
