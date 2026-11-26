package vn.edu.hust.dmhust.modules.identity.application.port.read;

import java.util.UUID;

/** The session and account a refresh token was issued for. */
public record RefreshOwnerRow(UUID sessionId, UUID accountId) {}
