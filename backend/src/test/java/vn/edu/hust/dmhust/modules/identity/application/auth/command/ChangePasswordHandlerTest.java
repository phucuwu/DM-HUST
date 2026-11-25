package vn.edu.hust.dmhust.modules.identity.application.auth.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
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
import org.springframework.transaction.PlatformTransactionManager;
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.modules.identity.application.auth.port.PasswordHashing;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.identity.domain.PasswordPolicy;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountSecurityRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ErrorKind;

class ChangePasswordHandlerTest {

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
    ChangePasswordHandler handler =
        new ChangePasswordHandler(
            identity,
            mock(AccountSecurityRepository.class),
            mock(SessionWriteRepository.class),
            PasswordPolicy.withBundledList(),
            hasher,
            mock(IdentityAuditEvents.class),
            mock(PlatformTransactionManager.class),
            Clock.fixed(Instant.parse("2026-11-25T00:00:00Z"), ZoneOffset.UTC));

    String oversized = "a".repeat(PasswordPolicy.MAX_LENGTH + 1);
    DomainException ex =
        catchThrowableOfType(
            DomainException.class, () -> handler.change(oversized, "a valid new passphrase"));

    assertThat(ex.kind()).isEqualTo(ErrorKind.VALIDATION_FAILED);
    assertThat(ex.details())
        .anySatisfy(d -> {
          assertThat(d.field()).isEqualTo("currentPassword");
          assertThat(d.code()).isEqualTo("TOO_LONG");
        });
    verify(hasher, never()).matches(any(), any());
    verify(hasher, never()).hash(any());
  }
}
