package vn.edu.hust.dmhust.modules.identity.application.auth.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.modules.identity.application.port.read.SessionReadRepository;
import vn.edu.hust.dmhust.modules.identity.domain.SessionAccount;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.platform.error.DomainException;

class RefreshCredentialHandlerTest {

  private static final Instant NOW = Instant.parse("2026-11-25T00:00:00Z");

  @Test
  void concurrentDeactivationBetweenPeekAndRotateIsNotMisclassifiedAsReuse() {
    SessionReadRepository read = mock(SessionReadRepository.class);
    SessionWriteRepository write = mock(SessionWriteRepository.class);
    IdentityAuditEvents audit = mock(IdentityAuditEvents.class);
    PlatformTransactionManager tx = mock(PlatformTransactionManager.class);
    when(tx.getTransaction(any())).thenReturn(mock(TransactionStatus.class));

    UUID sessionId = UUID.randomUUID();
    UUID accountId = UUID.randomUUID();
    when(read.refreshOwner(any()))
        .thenReturn(Optional.of(new SessionReadRepository.RefreshOwner(sessionId, accountId)));
    when(read.peekSession(sessionId, accountId, NOW))
        .thenReturn(Optional.of(new SessionAccount("STAFF", false)))
        .thenReturn(Optional.empty());
    when(write.rotateRefreshToken(any(), any(), eq(NOW))).thenReturn(Optional.empty());

    RefreshCredentialHandler handler =
        new RefreshCredentialHandler(read, write, audit, tx, Clock.fixed(NOW, ZoneOffset.UTC));

    DomainException ex =
        catchThrowableOfType(DomainException.class, () -> handler.refresh("some-refresh-token"));

    assertThat(ex.code()).isEqualTo("AUTH_REQUIRED");
    verify(write, never()).revokeSession(any(), any(), any());
    verify(audit, never()).record(any());
  }

  @Test
  void liveSessionWithAlreadyRotatedTokenStillRevokesForReuse() {
    SessionReadRepository read = mock(SessionReadRepository.class);
    SessionWriteRepository write = mock(SessionWriteRepository.class);
    IdentityAuditEvents audit = mock(IdentityAuditEvents.class);
    PlatformTransactionManager tx = mock(PlatformTransactionManager.class);
    when(tx.getTransaction(any())).thenReturn(mock(TransactionStatus.class));

    UUID sessionId = UUID.randomUUID();
    UUID accountId = UUID.randomUUID();
    when(read.refreshOwner(any()))
        .thenReturn(Optional.of(new SessionReadRepository.RefreshOwner(sessionId, accountId)));
    when(read.peekSession(sessionId, accountId, NOW))
        .thenReturn(Optional.of(new SessionAccount("STAFF", false)));
    when(write.rotateRefreshToken(any(), any(), eq(NOW))).thenReturn(Optional.empty());
    when(write.revokeSession(sessionId, RefreshCredentialHandler.REUSE, NOW)).thenReturn(1);

    RefreshCredentialHandler handler =
        new RefreshCredentialHandler(read, write, audit, tx, Clock.fixed(NOW, ZoneOffset.UTC));

    DomainException ex =
        catchThrowableOfType(DomainException.class, () -> handler.refresh("some-refresh-token"));

    assertThat(ex.code()).isEqualTo("AUTH_REQUIRED");
    verify(write).revokeSession(sessionId, RefreshCredentialHandler.REUSE, NOW);
    verify(audit).record(any());
  }
}
