package vn.edu.hust.dmhust.modules.finance.infrastructure.housing;

import java.time.LocalDate;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.finance.contract.ConflictKind;
import vn.edu.hust.dmhust.modules.finance.contract.GeneratedObligationGuard;
import vn.edu.hust.dmhust.modules.finance.contract.ObligationChange;
import vn.edu.hust.dmhust.modules.finance.contract.ObligationCheck;
import vn.edu.hust.dmhust.modules.finance.contract.ObligationConflict;
import vn.edu.hust.dmhust.modules.housing.contract.GeneratedObligationProbe;

/**
 * Finance answers housing's {@link GeneratedObligationProbe} with its own {@link
 * GeneratedObligationGuard} (record 29). Housing declares the probe so that it never depends on
 * Finance, which already reads {@code housing.contract}. Housing calls it after its own locks, in
 * the same transaction; the guard takes no lock and writes nothing.
 */
@Component
public class GeneratedObligationProbeAdapter implements GeneratedObligationProbe {

  private final GeneratedObligationGuard guard;

  public GeneratedObligationProbeAdapter(GeneratedObligationGuard guard) {
    this.guard = guard;
  }

  // TRACE: US-S2-F15-004 AC-S2-F15-004-05 BR-RT-15 BR-RT-16 BR-RT-32 BR-RM-55
  @Override
  public ProtectedObligations check(HousingChange change) {
    ObligationCheck check =
        guard.checkChange(
            new ObligationChange(
                change.roomIds(),
                change.roomTypeIds(),
                Set.of(),
                change.effectiveFrom(),
                change.effectiveToExclusive(),
                change.kind().name()));
    var months = new TreeSet<LocalDate>();
    int noCharge = 0;
    for (ObligationConflict conflict : check.conflicts()) {
      months.add(conflict.billingMonth());
      if (conflict.kind() == ConflictKind.NO_CHARGE_RESULT) {
        noCharge++;
      }
    }
    return new ProtectedObligations(
        months.stream().toList(), check.invoiceIds(), noCharge, check.financeRevision());
  }
}
