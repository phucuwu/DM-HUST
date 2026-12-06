package vn.edu.hust.dmhust.modules.notification.contract;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/**
 * Whether an accommodation audit entry is within a staff member's current scope (S2-F17 contract
 * N-05; record 02 L-9 of 2.05). B implements it for domain {@code APPLICATION}, D for {@code
 * RESIDENCY}. The answer reveals nothing else about an out-of-scope entry.
 */
public interface AccommodationAuditScope {

  /** {@code APPLICATION} for 2.04, {@code RESIDENCY} for 2.05. */
  String domain();

  /** The subset of {@code auditEventIds} within the staff member's current scope. */
  Set<UUID> inScope(UUID staffAccountId, Collection<UUID> auditEventIds);

  /** The same answer for a record reference, for failure-queue entries (proposal P-06). */
  boolean recordInScope(UUID staffAccountId, String recordType, String recordRef);
}
