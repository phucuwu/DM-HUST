package vn.edu.hust.dmhust.modules.finance.application.evidence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.*;
import org.springframework.transaction.support.SimpleTransactionStatus;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

class ManageEvidenceResourceHandlerTest {
  private final FinanceActorGuard actors = mock(FinanceActorGuard.class);
  private final ManageEvidenceHandler evidence = mock(ManageEvidenceHandler.class);
  private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
  private final ManageEvidenceResourceHandler handler =
      new ManageEvidenceResourceHandler(manager, actors, evidence);
  private final UUID actor = UUID.randomUUID();

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void deniedAdmissionNeverParsesOrConsumesUntrustedInput() {
    when(actors.requirePreflight(Operation.FINANCE_EVIDENCE_MANAGE))
        .thenThrow(new AccessDeniedException("denied"));
    assertThatThrownBy(() ->
            handler.store(() -> {
              throw new AssertionError("Input must not be opened");
            }))
        .isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(manager, evidence);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-002-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void revocationAfterInputReadRollsBackWithoutPersistingAnArtifact() {
    var consumed = new AtomicBoolean();
    when(actors.requirePreflight(Operation.FINANCE_EVIDENCE_MANAGE)).thenReturn(actor);
    when(manager.getTransaction(any()))
        .thenAnswer(i -> {
          assertThat(consumed).isTrue();
          return new SimpleTransactionStatus();
        });
    when(actors.requireMutation(Operation.FINANCE_EVIDENCE_MANAGE))
        .thenThrow(new AccessDeniedException("revoked"));
    var stream =
        new ByteArrayInputStream(new byte[] {65}) {
          @Override
          public byte[] readNBytes(int length) throws IOException {
            consumed.set(true);
            return super.readNBytes(length);
          }
        };
    assertThatThrownBy(() ->
            handler.store(() ->
                new ManageEvidenceResourceHandler.Upload(
                    UUID.randomUUID(), FinanceEvidence.Kind.READING_SOURCE, "text/plain", stream)))
        .isInstanceOf(AccessDeniedException.class);
    verify(manager).rollback(any());
    verifyNoInteractions(evidence);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void unreadableSourceNeverStartsTheWriteTransaction() {
    when(actors.requirePreflight(Operation.FINANCE_EVIDENCE_MANAGE)).thenReturn(actor);
    var broken =
        new InputStream() {
          @Override
          public int read() throws IOException {
            throw new IOException("source unavailable");
          }
        };
    assertThatThrownBy(() ->
            handler.store(() ->
                new ManageEvidenceResourceHandler.Upload(
                    UUID.randomUUID(), FinanceEvidence.Kind.CORRECTION, "text/plain", broken)))
        .isInstanceOf(UncheckedIOException.class);
    verifyNoInteractions(manager, evidence);
    verify(actors, never()).requireMutation(any());
  }
}
