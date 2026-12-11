package vn.edu.hust.dmhust.modules.identity.application.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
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
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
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
