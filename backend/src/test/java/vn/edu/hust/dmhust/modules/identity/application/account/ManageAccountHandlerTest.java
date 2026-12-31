package vn.edu.hust.dmhust.modules.identity.application.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.modules.identity.application.auth.TemporaryPasswordGenerator;
import vn.edu.hust.dmhust.modules.identity.application.auth.port.PasswordHashing;
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountReadRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.identity.domain.PasswordPolicy;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountActionLinkWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.platform.audit.AuditedOperations;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ErrorKind;
import vn.edu.hust.dmhust.platform.ratelimit.RateLimiter;

class ManageAccountHandlerTest {

  @Test
  void delegatesAuthorizationToPermissionsAndMapsSelfResetAndNotFoundToDomainException() {
    UUID adminId = UUID.randomUUID();
    IdentityQueries identity = mock(IdentityQueries.class);
    when(identity.current())
        .thenReturn(
            Optional.of(
                new CurrentAccount(
                    adminId,
                    UUID.randomUUID(),
                    Classification.STAFF,
                    Set.of(RoleCode.SYSTEM_ADMINISTRATOR),
                    false)));
    Permissions permissions = mock(Permissions.class);
    AccountWriteRepository accounts = mock(AccountWriteRepository.class);
    TemporaryPasswordGenerator generator = mock(TemporaryPasswordGenerator.class);
    when(generator.generate()).thenReturn("temp-pass-123");
    PasswordHashing hasher = mock(PasswordHashing.class);
    when(hasher.hash("temp-pass-123")).thenReturn("hashed");
    PlatformTransactionManager tx = mock(PlatformTransactionManager.class);
    when(tx.getTransaction(any())).thenReturn(mock(TransactionStatus.class));

    ManageAccountHandler handler =
        new ManageAccountHandler(
            identity,
            permissions,
            accounts,
            mock(SessionWriteRepository.class),
            PasswordPolicy.withBundledList(),
            hasher,
            generator,
            mock(IdentityAuditEvents.class),
            mock(AuditedOperations.class),
            tx,
            mock(AccountReadRepository.class),
            mock(AccountActionLinkWriteRepository.class),
            mock(RateLimiter.class),
            runningDelivery(),
            Clock.fixed(Instant.parse("2026-11-25T00:00:00Z"), ZoneOffset.UTC));

    UUID missingTarget = UUID.randomUUID();
    when(accounts.lockPasswordHash(missingTarget)).thenReturn(Optional.empty());
    DomainException notFound =
        catchThrowableOfType(
            DomainException.class,
            () -> handler.resetPassword(missingTarget, "Synthetic test reason"));
    assertThat(notFound.kind()).isEqualTo(ErrorKind.NOT_FOUND);
    verify(permissions).require(Operation.PASSWORD_RESET);

    DomainException selfReset =
        catchThrowableOfType(
            DomainException.class, () -> handler.resetPassword(adminId, "Synthetic test reason"));
    assertThat(selfReset.kind()).isEqualTo(ErrorKind.FORBIDDEN);

    doThrow(new AccessDeniedException("denied"))
        .when(permissions)
        .require(Operation.PASSWORD_RESET);
    AccessDeniedException denied =
        catchThrowableOfType(
            AccessDeniedException.class,
            () -> handler.resetPassword(missingTarget, "Synthetic test reason"));
    assertThat(denied).isNotNull();
  }

  @Test
  void rejectsCurrentPasswordOver64CodePointsBeforeHashing() {
    IdentityQueries identity = mock(IdentityQueries.class);
    when(identity.current())
        .thenReturn(
            Optional.of(
                new CurrentAccount(
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    Classification.STAFF,
                    Set.of(RoleCode.HOUSING_MANAGER),
                    false)));
    PasswordHashing hasher = mock(PasswordHashing.class);
    ManageAccountHandler handler =
        new ManageAccountHandler(
            identity,
            mock(Permissions.class),
            mock(AccountWriteRepository.class),
            mock(SessionWriteRepository.class),
            PasswordPolicy.withBundledList(),
            hasher,
            mock(TemporaryPasswordGenerator.class),
            mock(IdentityAuditEvents.class),
            mock(AuditedOperations.class),
            mock(PlatformTransactionManager.class),
            mock(AccountReadRepository.class),
            mock(AccountActionLinkWriteRepository.class),
            mock(RateLimiter.class),
            runningDelivery(),
            Clock.fixed(Instant.parse("2026-11-25T00:00:00Z"), ZoneOffset.UTC));

    String oversized = "a".repeat(PasswordPolicy.MAX_LENGTH + 1);
    DomainException ex =
        catchThrowableOfType(
            DomainException.class,
            () -> handler.changePassword(oversized, "a valid new passphrase"));

    assertThat(ex.kind()).isEqualTo(ErrorKind.VALIDATION_FAILED);
    assertThat(ex.details())
        .anySatisfy(d -> {
          assertThat(d.field()).isEqualTo("currentPassword");
          assertThat(d.code()).isEqualTo("TOO_LONG");
        });
    verify(hasher, never()).matches(any(), any());
    verify(hasher, never()).hash(any());
  }

  @Test
  void changePasswordRunsPasswordHashingOutsideTheDatabaseTransaction() {
    UUID accountId = UUID.randomUUID();
    IdentityQueries identity = mock(IdentityQueries.class);
    when(identity.current())
        .thenReturn(
            Optional.of(
                new CurrentAccount(
                    accountId,
                    UUID.randomUUID(),
                    Classification.STAFF,
                    Set.of(RoleCode.HOUSING_MANAGER),
                    false)));
    AccountReadRepository readAccounts = mock(AccountReadRepository.class);
    when(readAccounts.findPasswordHashById(accountId)).thenReturn(Optional.of("{argon2}old"));
    AccountWriteRepository accounts = mock(AccountWriteRepository.class);
    when(accounts.lockPasswordHash(accountId)).thenReturn(Optional.of("{argon2}old"));
    when(accounts.temporaryPasswordExpiresAt(accountId)).thenReturn(Optional.empty());
    PasswordHashing hasher = mock(PasswordHashing.class);
    AtomicBoolean matchesInTx = new AtomicBoolean(true);
    AtomicBoolean hashInTx = new AtomicBoolean(true);
    when(hasher.matches("old passphrase", "{argon2}old"))
        .thenAnswer(call -> {
          matchesInTx.set(TransactionSynchronizationManager.isActualTransactionActive());
          return true;
        });
    when(hasher.hash("a valid new passphrase"))
        .thenAnswer(call -> {
          hashInTx.set(TransactionSynchronizationManager.isActualTransactionActive());
          return "{argon2}new";
        });
    AtomicBoolean lockInTx = new AtomicBoolean(false);
    when(accounts.lockPasswordHash(accountId))
        .thenAnswer(call -> {
          lockInTx.set(TransactionSynchronizationManager.isActualTransactionActive());
          return Optional.of("{argon2}old");
        });

    ManageAccountHandler handler =
        new ManageAccountHandler(
            identity,
            mock(Permissions.class),
            accounts,
            mock(SessionWriteRepository.class),
            PasswordPolicy.withBundledList(),
            hasher,
            mock(TemporaryPasswordGenerator.class),
            mock(IdentityAuditEvents.class),
            mock(AuditedOperations.class),
            trackingTransactionManager(),
            readAccounts,
            mock(AccountActionLinkWriteRepository.class),
            mock(RateLimiter.class),
            runningDelivery(),
            Clock.fixed(Instant.parse("2026-11-25T00:00:00Z"), ZoneOffset.UTC));

    handler.changePassword("old passphrase", "a valid new passphrase");

    assertThat(matchesInTx).isFalse();
    assertThat(hashInTx).isFalse();
    assertThat(lockInTx).isTrue();
    verify(accounts)
        .setPassword(eq(accountId), eq("{argon2}new"), eq(false), eq(accountId), any(), any());
  }

  @Test
  void changePasswordRejectsStaleConcurrentPasswordChangeCleanly() {
    UUID accountId = UUID.randomUUID();
    IdentityQueries identity = mock(IdentityQueries.class);
    when(identity.current())
        .thenReturn(
            Optional.of(
                new CurrentAccount(
                    accountId,
                    UUID.randomUUID(),
                    Classification.STAFF,
                    Set.of(RoleCode.HOUSING_MANAGER),
                    false)));
    AccountReadRepository readAccounts = mock(AccountReadRepository.class);
    when(readAccounts.findPasswordHashById(accountId)).thenReturn(Optional.of("{argon2}old"));
    AccountWriteRepository accounts = mock(AccountWriteRepository.class);
    when(accounts.lockPasswordHash(accountId)).thenReturn(Optional.of("{argon2}concurrent"));
    PasswordHashing hasher = mock(PasswordHashing.class);
    when(hasher.matches("old passphrase", "{argon2}old")).thenReturn(true);
    when(hasher.hash("a valid new passphrase")).thenReturn("{argon2}new");
    SessionWriteRepository sessions = mock(SessionWriteRepository.class);
    IdentityAuditEvents audit = mock(IdentityAuditEvents.class);

    ManageAccountHandler handler =
        new ManageAccountHandler(
            identity,
            mock(Permissions.class),
            accounts,
            sessions,
            PasswordPolicy.withBundledList(),
            hasher,
            mock(TemporaryPasswordGenerator.class),
            audit,
            mock(AuditedOperations.class),
            trackingTransactionManager(),
            readAccounts,
            mock(AccountActionLinkWriteRepository.class),
            mock(RateLimiter.class),
            runningDelivery(),
            Clock.fixed(Instant.parse("2026-11-25T00:00:00Z"), ZoneOffset.UTC));

    DomainException ex =
        catchThrowableOfType(
            DomainException.class,
            () -> handler.changePassword("old passphrase", "a valid new passphrase"));

    assertThat(ex.kind()).isEqualTo(ErrorKind.VALIDATION_FAILED);
    assertThat(ex.details())
        .anySatisfy(d -> {
          assertThat(d.field()).isEqualTo("currentPassword");
          assertThat(d.code()).isEqualTo("INCORRECT");
        });
    verify(accounts, never()).setPassword(any(), any(), anyBoolean(), any(), any(), any());
    verify(sessions, never()).revokeSessionsExcept(any(), any(), any(), any());
    verify(audit, never()).record(any());
  }

  private static PlatformTransactionManager trackingTransactionManager() {
    return new AbstractPlatformTransactionManager() {
      @Override
      protected Object doGetTransaction() {
        return new Object();
      }

      @Override
      protected void doBegin(Object transaction, TransactionDefinition definition) {}

      @Override
      protected void doCommit(DefaultTransactionStatus status) {}

      @Override
      protected void doRollback(DefaultTransactionStatus status) {}
    };
  }

  /** A delivery double whose transaction scope runs the work and sends nothing. */
  private static CredentialDelivery runningDelivery() {
    CredentialDelivery delivery = mock(CredentialDelivery.class);
    when(delivery.inTransaction(any(), any()))
        .thenAnswer(call ->
            call.<TransactionTemplate>getArgument(0)
                .execute(call.<TransactionCallback<?>>getArgument(1)));
    return delivery;
  }
}
