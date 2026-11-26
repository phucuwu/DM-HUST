package vn.edu.hust.dmhust.modules.identity.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** The outcome of deactivating or reactivating an account ({@code AccountStateChange}). */
@Schema(name = "AccountStateChange")
public record AccountStateChangeResponse(UUID accountId, String accountStatus, boolean changed) {}
