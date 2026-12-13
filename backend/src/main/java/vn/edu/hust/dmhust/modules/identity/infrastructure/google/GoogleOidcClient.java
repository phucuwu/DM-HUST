package vn.edu.hust.dmhust.modules.identity.infrastructure.google;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;
import vn.edu.hust.dmhust.modules.identity.application.google.port.GoogleOidc;
import vn.edu.hust.dmhust.modules.identity.application.google.port.GoogleRejectedException;
import vn.edu.hust.dmhust.modules.identity.domain.GoogleIssuer;

/**
 * Google's authorization code flow (S2-F12 slice S10, research R-15). Settings come from the
 * environment: {@code DMS_GOOGLE_CLIENT_ID}, {@code DMS_GOOGLE_CLIENT_SECRET} and {@code
 * DMS_GOOGLE_REDIRECT_URI}; the endpoints default to Google's and can be pointed elsewhere for
 * tests. Without a client id the feature is off; a client id without its secret or redirect URI
 * stops startup.
 */
// TRACE: US-S2-F12-006 AC-S2-F12-006-01 AC-S2-F12-006-03 BR-AUTH-177 BR-AUTH-180
@Component
public final class GoogleOidcClient implements GoogleOidc {

  /** The two issuer spellings Google's ID tokens use. */
  static final Set<String> ISSUERS = GoogleIssuer.SPELLINGS;

  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
  private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

  private final String clientId;
  private final String clientSecret;
  private final String redirectUri;
  private final String authorizationUri;
  private final String tokenUri;
  private final RestClient rest;
  private final JwtDecoder decoder;

  public GoogleOidcClient(
      @Value("${DMS_GOOGLE_CLIENT_ID:}") String clientId,
      @Value("${DMS_GOOGLE_CLIENT_SECRET:}") String clientSecret,
      @Value("${DMS_GOOGLE_REDIRECT_URI:}") String redirectUri,
      @Value("${DMS_GOOGLE_AUTHORIZATION_URI:https://accounts.google.com/o/oauth2/v2/auth}")
          String authorizationUri,
      @Value("${DMS_GOOGLE_TOKEN_URI:https://oauth2.googleapis.com/token}") String tokenUri,
      @Value("${DMS_GOOGLE_JWKS_URI:https://www.googleapis.com/oauth2/v3/certs}") String jwksUri,
      Clock clock) {
    this.clientId = clientId == null ? "" : clientId.strip();
    this.clientSecret = clientSecret == null ? "" : clientSecret.strip();
    this.redirectUri = redirectUri == null ? "" : redirectUri.strip();
    this.authorizationUri = authorizationUri;
    this.tokenUri = tokenUri;
    if (!this.clientId.isEmpty() && (this.clientSecret.isEmpty() || this.redirectUri.isEmpty())) {
      throw new IllegalStateException(
          "DMS_GOOGLE_CLIENT_ID is set, so DMS_GOOGLE_CLIENT_SECRET and DMS_GOOGLE_REDIRECT_URI"
              + " are required");
    }
    SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
    requests.setConnectTimeout(CONNECT_TIMEOUT);
    requests.setReadTimeout(READ_TIMEOUT);
    this.rest = RestClient.builder().requestFactory(requests).build();
    NimbusJwtDecoder nimbus =
        NimbusJwtDecoder.withJwkSetUri(jwksUri)
            .jwsAlgorithm(SignatureAlgorithm.RS256)
            .restOperations(new RestTemplate(requests))
            .build();
    JwtTimestampValidator expiry = new JwtTimestampValidator(Duration.ofSeconds(30));
    expiry.setClock(clock);
    List<OAuth2TokenValidator<Jwt>> checks =
        List.of(expiry, GoogleOidcClient::issuer, GoogleOidcClient.audience(this.clientId));
    nimbus.setJwtValidator(new DelegatingOAuth2TokenValidator<>(checks));
    this.decoder = nimbus;
  }

  @Override
  public boolean configured() {
    return !clientId.isEmpty();
  }

  @Override
  public String authorizationUrl(String state, String nonce) {
    return UriComponentsBuilder.fromUriString(authorizationUri)
        .queryParam("client_id", clientId)
        .queryParam("redirect_uri", redirectUri)
        .queryParam("response_type", "code")
        .queryParam("scope", "openid")
        .queryParam("state", state)
        .queryParam("nonce", nonce)
        .encode()
        .build()
        .toUriString();
  }

  @Override
  public GoogleSubject verify(String code, String expectedNonce) {
    MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
    form.add("grant_type", "authorization_code");
    form.add("code", code);
    form.add("client_id", clientId);
    form.add("client_secret", clientSecret);
    form.add("redirect_uri", redirectUri);
    Map<?, ?> tokens;
    try {
      tokens =
          rest.post()
              .uri(tokenUri)
              .contentType(MediaType.APPLICATION_FORM_URLENCODED)
              .body(form)
              .retrieve()
              .body(Map.class);
    } catch (RestClientException e) {
      throw new GoogleRejectedException("token exchange failed", e);
    }
    Object idToken = tokens == null ? null : tokens.get("id_token");
    if (!(idToken instanceof String token) || token.isBlank()) {
      throw new GoogleRejectedException("no ID token");
    }
    Jwt jwt;
    try {
      jwt = decoder.decode(token);
    } catch (JwtException e) {
      throw new GoogleRejectedException("ID token rejected", e);
    }
    String nonce = jwt.getClaimAsString("nonce");
    if (nonce == null || !nonce.equals(expectedNonce)) {
      throw new GoogleRejectedException("nonce mismatch");
    }
    String subject = jwt.getSubject();
    if (subject == null || subject.isBlank() || subject.length() > 255) {
      throw new GoogleRejectedException("bad subject");
    }
    // Both spellings are one issuer: the identity is always the canonical one.
    return new GoogleSubject(GoogleIssuer.canonical(jwt.getClaimAsString("iss")), subject);
  }

  private static OAuth2TokenValidatorResult issuer(Jwt jwt) {
    String issuer = jwt.getClaimAsString("iss");
    return issuer != null && ISSUERS.contains(issuer)
        ? OAuth2TokenValidatorResult.success()
        : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "issuer", null));
  }

  private static OAuth2TokenValidator<Jwt> audience(String clientId) {
    return jwt -> {
      List<String> audience = jwt.getAudience();
      return audience != null && audience.contains(clientId)
          ? OAuth2TokenValidatorResult.success()
          : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "audience", null));
    };
  }
}
