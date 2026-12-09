package vn.edu.hust.dmhust.platform.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** S2-F12 T034: rate-limit keys are one-way HMAC digests and never show the raw value. */
class RateLimitKeysTest {

  private static final String SECRET = Base64.getEncoder().encodeToString(new byte[32]);
  private static final String OTHER_SECRET =
      Base64.getEncoder()
          .encodeToString("another-secret-of-thirty-two-by!".getBytes(StandardCharsets.US_ASCII));

  @Test
  @Tag("AC-S2-F12-011-06")
  void anEmailKeyIsAnHmacOfTheNormalizedAddress() {
    RateLimitKeys keys = new RateLimitKeys(SECRET);

    String digest =
        keys.digest(RateLimitSubject.email("  Student.One@Example.TEST ")).orElseThrow();

    assertThat(digest).matches("[0-9a-f]{64}").doesNotContainIgnoringCase("student");
    assertThat(keys.digest(RateLimitSubject.email("student.one@example.test"))).contains(digest);
    assertThat(
            new RateLimitKeys(OTHER_SECRET)
                .digest(RateLimitSubject.email("student.one@example.test")))
        .isPresent()
        .isNotEqualTo(Optional.of(digest));
  }

  @Test
  @Tag("AC-S2-F12-011-06")
  void subjectsOfDifferentKindsNeverShareAKeyOrShowTheirValue() throws Exception {
    RateLimitKeys keys = new RateLimitKeys(SECRET);
    UUID account = UUID.randomUUID();
    RateLimitSubject address =
        RateLimitSubject.address(InetAddress.getByName("2001:db8:0:0:0:0:0:1"));

    assertThat(address).isEqualTo(RateLimitSubject.address(InetAddress.getByName("2001:db8::1")));
    assertThat(keys.digest(RateLimitSubject.account(account)))
        .isNotEqualTo(keys.digest(RateLimitSubject.email(account.toString())));
    assertThat(RateLimitSubject.email("student.one@example.test").toString())
        .isEqualTo("RateLimitSubject[email]");
    assertThat(RateLimitSubject.account(account).toString()).doesNotContain(account.toString());
  }

  @Test
  @Tag("AC-S2-F12-011-05")
  void withoutASecretThereIsNoKeyAndAnInvalidSecretStopsStartup() {
    assertThat(new RateLimitKeys("").configured()).isFalse();
    assertThat(new RateLimitKeys(null).digest(RateLimitSubject.email("a@example.test"))).isEmpty();
    assertThatThrownBy(() -> new RateLimitKeys("not base64!"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("DMS_RATE_LIMIT_KEY is not valid Base64");
    assertThatThrownBy(() -> new RateLimitKeys(Base64.getEncoder().encodeToString(new byte[16])))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("DMS_RATE_LIMIT_KEY must be at least 256 bits");
  }
}
