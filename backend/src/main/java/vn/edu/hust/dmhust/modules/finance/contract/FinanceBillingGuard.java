package vn.edu.hust.dmhust.modules.finance.contract;

import java.util.Set;
import java.util.UUID;

/**
 * Finance billing guard v1. C supplies the implementation; D takes it after its own early
 * identity/student/scope/shared-key/accommodation locks and before changing residency facts.
 * Finance takes the same guards before reading source snapshots and writing charges.
 *
 * <p>MANDATORY read-write caller transaction, held until commit/rollback; all affected student IDs
 * must be known before entering the finance tier. Never call back into earlier source locks.
 * Callers must already hold any required student FK parent locks. This port performs no actor
 * authorization, source query, clearance transition or debt calculation.
 */
public interface FinanceBillingGuard {
  void lock(Set<UUID> studentAccountIds);
}
