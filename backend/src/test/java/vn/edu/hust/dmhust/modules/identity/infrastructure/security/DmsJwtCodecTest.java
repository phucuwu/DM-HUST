package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.util.Base64URL;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** SD-03: DMS access JWTs are HS256 only, carry no authority, and expire after 10 minutes. */
class DmsJwtCodecTest {

  private static final Instant NOW = Instant.parse("2026-11-21T08:00:00Z");
  private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
  private static final String CURRENT = randomKey(32);
  private static final String PREVIOUS = randomKey(32);

  private final DmsJwtCodec codec = new DmsJwtCodec(CURRENT, PREVIOUS, CLOCK);
  private final UUID account = UUID.randomUUID();
  private final UUID session = UUID.randomUUID();

  @Test
  void anHs256TokenRoundTrips() throws Exception {
    String token = codec.encode(account, session);

    DmsJwtCodec.AccessToken decoded = codec.decode(token);
    assertThat(decoded.accountId()).isEqualTo(account);
    assertThat(decoded.sessionId()).isEqualTo(session);
    assertThat(SignedJWT.parse(token).getHeader().getAlgorithm()).isEqualTo(JWSAlgorithm.HS256);
    assertThat(SignedJWT.parse(token).getHeader().getKeyID()).isEqualTo(codec.currentKeyId());
  }

  @Test
  void theClaimsAreExactlyTheSixAndExpireAfterTenMinutes() throws Exception {
    JWTClaimsSet claims = SignedJWT.parse(codec.encode(account, session)).getJWTClaimsSet();

    assertThat(claims.getClaims().keySet())
        .containsExactlyInAnyOrder("iss", "sub", "sid", "iat", "exp", "jti");
    assertThat(claims.getIssuer()).isEqualTo("dms");
    assertThat(claims.getSubject()).isEqualTo(account.toString());
    assertThat(claims.getStringClaim("sid")).isEqualTo(session.toString());
    assertThat(claims.getIssueTime().toInstant()).isEqualTo(NOW);
    assertThat(
            Duration.between(
                claims.getIssueTime().toInstant(), claims.getExpirationTime().toInstant()))
        .isEqualTo(Duration.ofMinutes(10));
  }

  @Test
  void aTokenExpiresExactlyTenMinutesAfterIssue() {
    String token = codec.encode(account, session);
    DmsJwtCodec later =
        new DmsJwtCodec(CURRENT, PREVIOUS, Clock.fixed(NOW.plusSeconds(599), ZoneOffset.UTC));
    assertThat(later.decode(token).sessionId()).isEqualTo(session);
    DmsJwtCodec expired =
        new DmsJwtCodec(CURRENT, PREVIOUS, Clock.fixed(NOW.plusSeconds(600), ZoneOffset.UTC));
    assertThatThrownBy(() -> expired.decode(token))
        .isInstanceOf(DmsJwtCodec.InvalidTokenException.class);
  }

  @Test
  @Tag("AC-S1-F02-002-18")
  void tokensWithAnyOtherAlgorithmAreRejected() throws Exception {
    JWTClaimsSet claims = validClaims();

    // alg "none": an unsigned token built by hand.
    String none =
        Base64URL.encode("{\"alg\":\"none\",\"kid\":\"" + codec.currentKeyId() + "\"}")
            + "."
            + Base64URL.encode(claims.toString())
            + ".";
    assertRejected(none);

    // RS256 with an attacker's key pair.
    KeyPairGenerator rsa = KeyPairGenerator.getInstance("RSA");
    rsa.initialize(2048);
    SignedJWT rs256 =
        new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(codec.currentKeyId()).build(), claims);
    rs256.sign(new RSASSASigner(rsa.generateKeyPair().getPrivate()));
    assertRejected(rs256.serialize());

    // HS512, even with a key that contains the real one.
    byte[] longKey = new byte[64];
    System.arraycopy(Base64.getDecoder().decode(CURRENT), 0, longKey, 0, 32);
    SignedJWT hs512 =
        new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.HS512).keyID(codec.currentKeyId()).build(), claims);
    hs512.sign(new MACSigner(longKey));
    assertRejected(hs512.serialize());
  }

  @Test
  @Tag("AC-S1-F02-002-18")
  void aTokenSignedWithThePreviousKeyIsAcceptedAndAnUnknownKeyIsRejected() throws Exception {
    DmsJwtCodec beforeRotation = new DmsJwtCodec(PREVIOUS, null, CLOCK);
    String oldToken = beforeRotation.encode(account, session);
    assertThat(codec.decode(oldToken).accountId()).isEqualTo(account);

    DmsJwtCodec stranger = new DmsJwtCodec(randomKey(32), null, CLOCK);
    assertRejected(stranger.encode(account, session));

    // The right kid with a forged signature.
    SignedJWT forged =
        new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.HS256).keyID(codec.currentKeyId()).build(),
            validClaims());
    forged.sign(new MACSigner(Base64.getDecoder().decode(randomKey(32))));
    assertRejected(forged.serialize());
  }

  @Test
  @Tag("AC-S1-F02-002-18")
  void aTokenFromAnotherIssuerIsRejected() throws Exception {
    JWTClaimsSet google =
        new JWTClaimsSet.Builder(validClaims()).issuer("https://accounts.google.com").build();
    SignedJWT jwt =
        new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.HS256).keyID(codec.currentKeyId()).build(), google);
    jwt.sign(new MACSigner(Base64.getDecoder().decode(CURRENT)));
    assertRejected(jwt.serialize());
    assertRejected("not-a-jwt");
  }

  @Test
  void startupFailsOnAMissingOrShortKeyWithoutRevealingIt() {
    String shortKey = randomKey(31);
    assertThatThrownBy(() -> new DmsJwtCodec(shortKey, null, CLOCK))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("DMS_JWT_SIGNING_KEY")
        .hasMessageNotContaining(shortKey);
    assertThatThrownBy(() -> new DmsJwtCodec("", null, CLOCK))
        .hasMessageContaining("DMS_JWT_SIGNING_KEY");
    assertThatThrownBy(() -> new DmsJwtCodec("not base64 !", null, CLOCK))
        .hasMessageContaining("DMS_JWT_SIGNING_KEY");
    assertThatThrownBy(() -> new DmsJwtCodec(CURRENT, randomKey(16), CLOCK))
        .hasMessageContaining("DMS_JWT_PREVIOUS_SIGNING_KEY");
  }

  private JWTClaimsSet validClaims() {
    return new JWTClaimsSet.Builder()
        .issuer("dms")
        .subject(account.toString())
        .claim("sid", session.toString())
        .issueTime(Date.from(NOW))
        .expirationTime(Date.from(NOW.plusSeconds(600)))
        .jwtID(UUID.randomUUID().toString())
        .build();
  }

  private void assertRejected(String token) {
    assertThatThrownBy(() -> codec.decode(token))
        .isInstanceOf(DmsJwtCodec.InvalidTokenException.class);
  }

  private static String randomKey(int bytes) {
    byte[] key = new byte[bytes];
    new SecureRandom().nextBytes(key);
    return Base64.getEncoder().encodeToString(key);
  }
}
