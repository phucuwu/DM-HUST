package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;

public record EvidenceRow(
    UUID id,
    FinanceEvidence.Kind kind,
    String sha256,
    int sizeBytes,
    String mediaType,
    UUID actorId,
    Instant createdAt,
    boolean retentionHeld) {}
