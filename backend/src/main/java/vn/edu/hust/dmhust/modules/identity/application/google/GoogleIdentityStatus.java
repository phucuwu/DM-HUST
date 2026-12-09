package vn.edu.hust.dmhust.modules.identity.application.google;

import java.time.Instant;

/** Whether the account has a linked Google identity, and whether Google is configured. */
public record GoogleIdentityStatus(boolean linked, Instant linkedAt, boolean available) {}
