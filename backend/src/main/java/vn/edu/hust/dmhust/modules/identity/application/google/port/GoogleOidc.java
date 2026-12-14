package vn.edu.hust.dmhust.modules.identity.application.google.port;

/**
 * Google's OpenID Connect authorization code flow, as DMS uses it (S2-F12 slice S10, research
 * R-15). The production adapter talks to Google; tests point it at a local identity provider.
 */
public interface GoogleOidc {

  /** The verified identity: issuer and subject, never the email (BR-AUTH-177). */
  record GoogleSubject(String issuer, String subject) {}

  /** Whether the Google client settings are present. */
  boolean configured();

  /** Where to send the browser: scope {@code openid}, response type {@code code}. */
  String authorizationUrl(String state, String nonce);

  /**
   * Exchanges the code on the server with the client secret, then verifies the ID token's
   * signature, issuer, audience, expiry and nonce.
   *
   * @throws GoogleRejectedException when the exchange fails or any check does not hold
   */
  GoogleSubject verify(String code, String expectedNonce);
}
