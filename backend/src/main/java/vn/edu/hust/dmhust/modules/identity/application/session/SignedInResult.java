package vn.edu.hust.dmhust.modules.identity.application.session;

import java.util.UUID;

/** The opened session; the caller issues the access token and sets both cookies. */
public record SignedInResult(UUID accountId, UUID sessionId, String refreshToken) {}
