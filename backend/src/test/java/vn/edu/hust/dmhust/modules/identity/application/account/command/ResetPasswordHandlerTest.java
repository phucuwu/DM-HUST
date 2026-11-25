package vn.edu.hust.dmhust.modules.identity.application.account.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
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
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.modules.identity.application.auth.TemporaryPasswordGenerator;
import vn.edu.hust.dmhust.modules.identity.application.auth.port.PasswordHashing;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountSecurityRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ErrorKind;

class ResetPasswordHandlerTest {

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
    AccountSecurityRepository statements = mock(AccountSecurityRepository.class);
    TemporaryPasswordGenerator generator = mock(TemporaryPasswordGenerator.class);
    when(generator.generate()).thenReturn("temp-pass-123");
    PasswordHashing hasher = mock(PasswordHashing.class);
    when(hasher.hash("temp-pass-123")).thenReturn("hashed");
    PlatformTransactionManager tx = mock(PlatformTransactionManager.class);
    when(tx.getTransaction(org.mockito.ArgumentMatchers.any()))
        .thenReturn(mock(TransactionStatus.class));

    ResetPasswordHandler handler =
        new ResetPasswordHandler(
            identity,
            permissions,
            statements,
            mock(SessionWriteRepository.class),
            hasher,
            generator,
            mock(IdentityAuditEvents.class),
            tx,
            Clock.fixed(Instant.parse("2026-11-25T00:00:00Z"), ZoneOffset.UTC));

    UUID missingTarget = UUID.randomUUID();
    when(statements.lockPasswordHash(missingTarget)).thenReturn(Optional.empty());
    DomainException notFound =
        catchThrowableOfType(DomainException.class, () -> handler.reset(missingTarget));
    assertThat(notFound.kind()).isEqualTo(ErrorKind.NOT_FOUND);
    verify(permissions).require(Operation.PASSWORD_RESET);

    DomainException selfReset =
        catchThrowableOfType(DomainException.class, () -> handler.reset(adminId));
    assertThat(selfReset.kind()).isEqualTo(ErrorKind.FORBIDDEN);

    doThrow(new AccessDeniedException("denied"))
        .when(permissions)
        .require(Operation.PASSWORD_RESET);
    AccessDeniedException denied =
        catchThrowableOfType(AccessDeniedException.class, () -> handler.reset(missingTarget));
    assertThat(denied).isNotNull();
  }
}
