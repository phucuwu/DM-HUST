package vn.edu.hust.dmhust.modules.identity.domain.repository.write;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.domain.StaffTarget;

/**
 * Staff account writes (S2-F12 slice S6). Lock order of a role change (data-model.md section 3):
 * the {@code role} row of System Administrator, then {@code user_account}, then the account's role
 * rows. Operations join the caller's transaction.
 */
public interface StaffAccountWriteRepository {

  /** Locks the System Administrator {@code role} row: the last-administrator guard. */
  void lockAdministratorRole();

  /** Locks the account {@code FOR UPDATE} and reads its classification, status and roles. */
  Optional<StaffTarget> lockAccount(UUID accountId);

  /** Active accounts other than {@code accountId} that hold System Administrator. */
  int otherActiveAdministrators(UUID accountId);

  /**
   * Inserts an Active Staff account with a temporary password and its roles.
   *
   * @throws DuplicateAccountEmailException when any account already uses the email, ignoring case
   */
  void createStaff(
      UUID accountId,
      String email,
      String fullName,
      String passwordHash,
      Instant temporaryExpiresAt,
      Set<RoleCode> roles,
      UUID actor,
      Instant now);

  /** Makes the account's role rows exactly {@code roles}. */
  void applyRoles(UUID accountId, Set<RoleCode> roles, UUID actor, Instant now);
}
