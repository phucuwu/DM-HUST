package vn.edu.hust.dmhust.modules.finance.application.authorization;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.identity.contract.*;

class FinanceActorGuardTest {
  private final UUID actor = UUID.randomUUID();
  private final Permissions permissions = mock(Permissions.class);
  private final IdentityQueries identity = mock(IdentityQueries.class);
  private final AccountStatusQuery accounts = mock(AccountStatusQuery.class);
  private final RoleHolders roles = mock(RoleHolders.class);
  private final FinanceActorGuard guard =
      new FinanceActorGuard(permissions, identity, accounts, roles);

  @AfterEach
  void clearTransactionFlags() {
    TransactionSynchronizationManager.setActualTransactionActive(false);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
  }

  private void caller(boolean active, boolean financeRole) {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
    when(identity.current())
        .thenReturn(
            Optional.of(
                new CurrentAccount(
                    actor,
                    UUID.randomUUID(),
                    Classification.STAFF,
                    Set.of(RoleCode.FINANCE_STAFF),
                    false)));
    when(accounts.lockForShare(actor))
        .thenReturn(
            Optional.of(new AccountStatusQuery.AccountStatus(actor, Classification.STAFF, active)));
    when(accounts.find(actor))
        .thenReturn(
            Optional.of(new AccountStatusQuery.AccountStatus(actor, Classification.STAFF, active)));
    when(roles.holds(actor, RoleCode.FINANCE_STAFF)).thenReturn(financeRole);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-49")
  void activeFinanceMemberCanEnterAnyFinanceMutationWithoutBuildingScope() {
    caller(true, true);
    assertThat(guard.requireMutation(Operation.FINANCE_BILLING_ISSUE)).isEqualTo(actor);
    verify(permissions).require(Operation.FINANCE_BILLING_ISSUE);
    verify(accounts).lockForShare(actor);
    verify(roles).holds(actor, RoleCode.FINANCE_STAFF);
  }

  @Test
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void revokedRoleOrInactiveAccountCannotEnterAfterTheAccountLock() {
    caller(true, false);
    assertThatThrownBy(() -> guard.requireMutation(Operation.FINANCE_BILLING_ISSUE))
        .isInstanceOf(AccessDeniedException.class);
    when(accounts.lockForShare(actor))
        .thenReturn(
            Optional.of(new AccountStatusQuery.AccountStatus(actor, Classification.STAFF, false)));
    assertThatThrownBy(() -> guard.requireMutation(Operation.FINANCE_BILLING_ISSUE))
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void callerMustHoldWriteTransactionAndChooseOnlyFinanceMutation() {
    assertThatIllegalStateException()
        .isThrownBy(() -> guard.requireMutation(Operation.FINANCE_BILLING_ISSUE));
    TransactionSynchronizationManager.setActualTransactionActive(true);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
    assertThatIllegalStateException()
        .isThrownBy(() -> guard.requireMutation(Operation.FINANCE_BILLING_ISSUE));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> guard.requireMutation(Operation.FINANCE_BILLING_READ));
    verifyNoInteractions(permissions, identity, accounts, roles);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void readGuardAllowsActiveFinanceMemberWithoutRowLockAndRejectsRevokedRoleOrMutations() {
    caller(true, true);
    TransactionSynchronizationManager.setActualTransactionActive(false);
    assertThat(guard.requireRead(Operation.FINANCE_INVOICE_READ)).isEqualTo(actor);
    verify(permissions).require(Operation.FINANCE_INVOICE_READ);
    verify(accounts).find(actor);
    verify(accounts, never()).lockForShare(actor);
    when(roles.holds(actor, RoleCode.FINANCE_STAFF)).thenReturn(false);
    assertThatThrownBy(() -> guard.requireRead(Operation.FINANCE_INVOICE_READ))
        .isInstanceOf(AccessDeniedException.class);
    when(roles.holds(actor, RoleCode.FINANCE_STAFF)).thenReturn(true);
    when(accounts.find(actor))
        .thenReturn(
            Optional.of(new AccountStatusQuery.AccountStatus(actor, Classification.STAFF, false)));
    assertThatThrownBy(() -> guard.requireRead(Operation.FINANCE_INVOICE_READ))
        .isInstanceOf(AccessDeniedException.class);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> guard.requireRead(Operation.FINANCE_BILLING_ISSUE));
    when(accounts.find(actor)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> guard.requireRead(Operation.FINANCE_INVOICE_READ))
        .isInstanceOf(AccessDeniedException.class)
        .hasMessageContaining("no longer exists");
    when(accounts.find(actor))
        .thenReturn(
            Optional.of(new AccountStatusQuery.AccountStatus(actor, Classification.STUDENT, true)));
    assertThatThrownBy(() -> guard.requireRead(Operation.FINANCE_INVOICE_READ))
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void referenceMetadataUsesTheExistingReadGrantWithoutGrantingFinancialMutation() {
    caller(true, true);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> guard.requireMutation(Operation.FINANCE_INVOICE_READ));
    assertThat(guard.requireReferencePreflight()).isEqualTo(actor);
    assertThat(guard.requireReferenceCapture()).isEqualTo(actor);
    verify(permissions, times(2)).require(Operation.FINANCE_INVOICE_READ);
    verify(accounts).lockForShare(actor);
    verify(permissions, never()).require(Operation.FINANCE_BILLING_ISSUE);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void referenceCaptureRequiresAWriteTransactionAndFreshActiveFinanceAfterTheLock() {
    assertThatIllegalStateException().isThrownBy(guard::requireReferenceCapture);
    caller(true, false);
    assertThatThrownBy(guard::requireReferenceCapture).isInstanceOf(AccessDeniedException.class);
    caller(false, true);
    assertThatThrownBy(guard::requireReferenceCapture).isInstanceOf(AccessDeniedException.class);
    caller(true, true);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
    assertThatIllegalStateException().isThrownBy(guard::requireReferenceCapture);
  }
}
