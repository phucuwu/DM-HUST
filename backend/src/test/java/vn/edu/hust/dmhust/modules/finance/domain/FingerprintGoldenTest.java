package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.finance.application.meter.ManageMeterReplacementHandler;
import vn.edu.hust.dmhust.modules.finance.application.tariff.ManageTariffHandler;

/**
 * Golden values for Finance request fingerprints (S3-F19 RF-03). The digests are stored and
 * compared on replay, so the hashing refactor must keep every byte. The expected values were
 * computed independently and pass against the code before the refactor.
 */
class FingerprintGoldenTest {

  @Test
  @Tag("AC-S3-F19-003-02")
  void tariffFingerprintIsUnchanged() throws Exception {
    Method digest = ManageTariffHandler.class.getDeclaredMethod("digest", String[].class);
    digest.setAccessible(true);

    Object hex =
        digest.invoke(
            null, (Object) new String[] {"ELECTRICITY", "2027-01", "3500.00", "Ph\u00f2ng 101"});

    assertThat(hex).isEqualTo("96d4954371f62eb18c75460b561f8be72028f84e8bddae88b5aaa26e7270ff8d");
  }

  @Test
  @Tag("AC-S3-F19-003-02")
  void meterReplacementFingerprintIsUnchanged() throws Exception {
    Method digest =
        ManageMeterReplacementHandler.class.getDeclaredMethod(
            "digest", String.class, String[].class);
    digest.setAccessible(true);

    Object hex =
        digest.invoke(
            null, "F15-METER-REPLACE:v1", new String[] {"a", "", "\u0111\u1ed3ng h\u1ed3"});

    assertThat(hex).isEqualTo("1717b04ca6564b07032e95ad43358a1e89be1a639a9f4a46a20b3f1f8c63424e");
  }

  @Test
  @Tag("AC-S3-F19-003-02")
  void sha256MatchesTheStandardVectors() {
    assertThat(Sha256.hex(""))
        .isEqualTo("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");
    assertThat(Sha256.hex("abc"))
        .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    assertThat(Sha256.hex(new byte[] {'a', 'b', 'c'})).isEqualTo(Sha256.hex("abc"));
  }
}
