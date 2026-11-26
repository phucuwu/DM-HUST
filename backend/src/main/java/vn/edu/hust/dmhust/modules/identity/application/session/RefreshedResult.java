package vn.edu.hust.dmhust.modules.identity.application.session;

import java.util.UUID;

/** The rotated credential: a new access token is issued for this session. */
public record RefreshedResult(UUID accountId, UUID sessionId, String refreshToken) {}
