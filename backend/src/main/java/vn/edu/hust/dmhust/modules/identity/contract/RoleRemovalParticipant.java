package vn.edu.hust.dmhust.modules.identity.contract;

import java.time.Instant;
import java.util.UUID;

/**
 * Told when a System Administrator removes a role from an account (S2-F12 slice S7). Another module
 * implements it and identity calls every implementation, so identity never depends on that module.
 * Housing ends the account's building assignments when the Accommodation Staff role goes
 * (AC-S2-F12-008-07; [DEC12] BA-1, option A).
 *
 * <p>The call runs inside the role change's transaction (MANDATORY), after identity has locked the
 * account {@code FOR UPDATE} and replaced its roles, so it follows the lock order {@code role} →
 * {@code user_account} → {@code staff_building_assignment}. An exception rolls the role change
 * back.
 */
public interface RoleRemovalParticipant {

  /** {@code role} was removed from {@code accountId} by {@code actorId}, at {@code at}. */
  void roleRemoved(UUID accountId, RoleCode role, UUID actorId, String reason, Instant at);
}
