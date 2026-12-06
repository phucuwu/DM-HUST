package vn.edu.hust.dmhust.modules.identity.application.port.read;

import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;

/** An account's classification and status, as read for {@code AccountStatusQuery}. */
public record AccountStatusRow(UUID id, Classification classification, boolean active) {}
