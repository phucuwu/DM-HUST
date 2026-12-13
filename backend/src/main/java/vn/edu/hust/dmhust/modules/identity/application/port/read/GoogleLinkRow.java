package vn.edu.hust.dmhust.modules.identity.application.port.read;

import java.time.Instant;

/** When the account's Google identity was linked (AC-S2-F12-006-01); the subject is not shown. */
public record GoogleLinkRow(Instant linkedAt) {}
