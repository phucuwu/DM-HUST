package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.function.Supplier;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.FinancialReferenceReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.FinancialReadReference;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.DomainException;

/** Internal resolver for later same-reference Finance reads, no additional HTTP route. */
public final class ReadFinancialReferenceHandler {
  private final FinanceActorGuard actors;
  private final FinancialReferenceReadRepository references;

  public ReadFinancialReferenceHandler(
      FinanceActorGuard actors, FinancialReferenceReadRepository references) {
    this.actors = Objects.requireNonNull(actors);
    this.references = Objects.requireNonNull(references);
  }

  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-008 AC-S2-F15-008-03
  public FinancialReadReference resolve(Supplier<UUID> input) {
    var actor = actors.requirePreflight(Operation.FINANCE_INVOICE_READ);
    return references
        .find(Objects.requireNonNull(input.get()), context(actor))
        .orElseThrow(DomainException::notFound);
  }

  static String context(UUID actor) {
    return digest(
        "F15-FINANCE-READ-CONTEXT:v1\nFINANCE_INVOICE_READ\nDORMITORY_ALL\n"
            + Objects.requireNonNull(actor));
  }

  static String digest(String value) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException missing) {
      throw new IllegalStateException("SHA-256 unavailable", missing);
    }
  }
}
