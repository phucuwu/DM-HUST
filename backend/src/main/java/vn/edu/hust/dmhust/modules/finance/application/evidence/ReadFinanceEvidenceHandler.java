package vn.edu.hust.dmhust.modules.finance.application.evidence;

import java.util.*;
import java.util.function.Supplier;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.EvidenceRow;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

/** Finance-only read admission before transport parsing and private byte access. */
public final class ReadFinanceEvidenceHandler {
  private final FinanceActorGuard actors;
  private final ReadEvidenceHandler evidence;

  public ReadFinanceEvidenceHandler(FinanceActorGuard actors, ReadEvidenceHandler evidence) {
    this.actors = Objects.requireNonNull(actors);
    this.evidence = Objects.requireNonNull(evidence);
  }

  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-010 AC-S2-F15-010-04 BR-S2-NOT-02
  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public Optional<EvidenceRow> metadata(Supplier<UUID> id) {
    actors.requireRead(Operation.FINANCE_EVIDENCE_READ);
    return evidence.metadata(Objects.requireNonNull(id.get()));
  }

  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public Optional<ReadEvidenceHandler.Verified> read(Supplier<UUID> id) {
    actors.requireRead(Operation.FINANCE_EVIDENCE_READ);
    return evidence.read(Objects.requireNonNull(id.get()));
  }
}
