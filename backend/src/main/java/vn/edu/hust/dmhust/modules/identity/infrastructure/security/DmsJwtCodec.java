package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.OctetSequenceKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.BadJOSEException;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jose.util.Base64URL;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * DMS access JWTs (research SD-03; T005 findings in research B13):
 *
 * <ul>
 *   <li>HS256 only; any other algorithm, {@code none} included, is rejected;
 *   <li>the header {@code kid} selects the current key or, after a rotation, the previous one;
 *   <li>claims are exactly {@code iss=dms}, {@code sub}, {@code sid}, {@code iat}, {@code exp} and
 *       {@code jti}: no role, email or profile state, because authorization reads DMS records on
 *       every request;
 *   <li>a token lives 10 minutes; validity is checked against the injected {@link Clock}.
 * </ul>
 *
 * Construction fails on a missing, malformed or short key, naming the variable, never its value.
 */
// TRACE: US-S1-F02-002 AC-S1-F02-002-18
public final class DmsJwtCodec {

  public static final String ISSUER = "dms";
  public static final Duration LIFETIME = Duration.ofMinutes(10);
  static final int MIN_KEY_BYTES = 32;
  private static final Set<String> CLAIMS = Set.of("iss", "sub", "sid", "iat", "exp", "jti");

  /** A verified access token. */
  public record AccessToken(
      UUID accountId, UUID sessionId, String tokenId, Instant issuedAt, Instant expiresAt) {}

  /** Any reason a token is not a valid DMS access token. The message never contains the token. */
  public static final class InvalidTokenException extends RuntimeException {
    InvalidTokenException(String reason) {
      super(reason);
    }

    InvalidTokenException(String reason, Throwable cause) {
      super(reason, cause);
    }
  }

  private final Clock clock;
  private final String currentKeyId;
  private final Set<String> keyIds;
  private final MACSigner signer;
  private final DefaultJWTProcessor<SecurityContext> processor;

  public DmsJwtCodec(String currentKeyBase64, String previousKeyBase64, Clock clock) {
    this.clock = clock;
    byte[] current = decodeKey(currentKeyBase64, "DMS_JWT_SIGNING_KEY");
    List<JWK> keys = new ArrayList<>();
    OctetSequenceKey currentKey = octetKey(current);
    keys.add(currentKey);
    if (previousKeyBase64 != null && !previousKeyBase64.isBlank()) {
      keys.add(octetKey(decodeKey(previousKeyBase64, "DMS_JWT_PREVIOUS_SIGNING_KEY")));
    }
    this.currentKeyId = currentKey.getKeyID();
    this.keyIds = Set.copyOf(keys.stream().map(JWK::getKeyID).toList());
    try {
      this.signer = new MACSigner(current);
    } catch (JOSEException e) {
      throw new IllegalStateException("DMS_JWT_SIGNING_KEY cannot be used for HS256", e);
    }
    this.processor = new DefaultJWTProcessor<>();
    processor.setJWSKeySelector(
        new JWSVerificationKeySelector<>(
            JWSAlgorithm.HS256, new ImmutableJWKSet<>(new JWKSet(keys))));
    // Claims are checked below against the injected clock, not the system clock.
    processor.setJWTClaimsSetVerifier((claims, context) -> {});
  }

  public String currentKeyId() {
    return currentKeyId;
  }

  /** A new access token for {@code sessionId} of {@code accountId}, signed with the current key. */
  public String encode(UUID accountId, UUID sessionId) {
    Instant now = clock.instant();
    JWTClaimsSet claims =
        new JWTClaimsSet.Builder()
            .issuer(ISSUER)
            .subject(accountId.toString())
            .claim("sid", sessionId.toString())
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plus(LIFETIME)))
            .jwtID(UUID.randomUUID().toString())
            .build();
    SignedJWT jwt =
        new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.HS256)
                .keyID(currentKeyId)
                .type(JOSEObjectType.JWT)
                .build(),
            claims);
    try {
      jwt.sign(signer);
    } catch (JOSEException e) {
      throw new IllegalStateException("Cannot sign an access token", e);
    }
    return jwt.serialize();
  }

  /**
   * @throws InvalidTokenException unless {@code token} is a DMS access token signed with a known
   *     key and valid now
   */
  public AccessToken decode(String token) {
    try {
      SignedJWT jwt = SignedJWT.parse(token);
      String kid = jwt.getHeader().getKeyID();
      if (kid == null || !keyIds.contains(kid)) {
        throw new InvalidTokenException("Unknown signing key");
      }
      JWTClaimsSet claims = processor.process(jwt, null);
      if (!claims.getClaims().keySet().equals(CLAIMS)) {
        throw new InvalidTokenException("Unexpected claim set");
      }
      if (!ISSUER.equals(claims.getIssuer())) {
        throw new InvalidTokenException("Wrong issuer");
      }
      Instant now = clock.instant();
      Instant issuedAt = claims.getIssueTime().toInstant();
      Instant expiresAt = claims.getExpirationTime().toInstant();
      if (issuedAt.isAfter(now) || !now.isBefore(expiresAt)) {
        throw new InvalidTokenException("Token is not valid now");
      }
      return new AccessToken(
          UUID.fromString(claims.getSubject()),
          UUID.fromString(claims.getStringClaim("sid")),
          claims.getJWTID(),
          issuedAt,
          expiresAt);
    } catch (InvalidTokenException e) {
      throw e;
    } catch (ParseException | BadJOSEException | JOSEException | RuntimeException e) {
      throw new InvalidTokenException("Invalid access token", e);
    }
  }

  private static byte[] decodeKey(String base64, String variable) {
    if (base64 == null || base64.isBlank()) {
      throw new IllegalStateException(
          variable + " is missing. Set a Base64 256-bit key (see backend/.env.example).");
    }
    byte[] key;
    try {
      key = Base64.getDecoder().decode(base64.strip());
    } catch (IllegalArgumentException e) {
      throw new IllegalStateException(variable + " is not valid Base64.");
    }
    if (key.length < MIN_KEY_BYTES) {
      throw new IllegalStateException(variable + " is shorter than 256 bits.");
    }
    return key;
  }

  private static OctetSequenceKey octetKey(byte[] key) {
    return new OctetSequenceKey.Builder(key)
        .keyID(keyId(key))
        .algorithm(JWSAlgorithm.HS256)
        .build();
  }

  /** A stable, non-secret key id: a prefix of the SHA-256 of the key. */
  private static String keyId(byte[] key) {
    try {
      byte[] digest = MessageDigest.getInstance("SHA-256").digest(key);
      return "k-" + Base64URL.encode(digest).toString().substring(0, 12);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is unavailable", e);
    }
  }
}
