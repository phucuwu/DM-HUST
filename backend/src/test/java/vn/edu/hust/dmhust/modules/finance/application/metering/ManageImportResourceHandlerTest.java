package vn.edu.hust.dmhust.modules.finance.application.metering;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.*;
import org.springframework.transaction.support.SimpleTransactionStatus;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ImportReadRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.DomainException;

class ManageImportResourceHandlerTest {
  private final FinanceActorGuard actors = mock(FinanceActorGuard.class);
  private final ReadingImportCommands commands = mock(ReadingImportCommands.class);
  private final ImportReadRepository imports = mock(ImportReadRepository.class);
  private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
  private final ManageImportResourceHandler handler =
      new ManageImportResourceHandler(manager, actors, commands, imports);
  private final UUID actor = UUID.randomUUID();

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void deniedPreflightDoesNotOpenOrParseTheBody() {
    when(actors.requirePreflight(Operation.FINANCE_READING_MANAGE))
        .thenThrow(new AccessDeniedException("Denied"));
    assertThatThrownBy(() ->
            handler.stageStream(
                () -> {
                  throw new AssertionError("Must not open body");
                },
                s -> {
                  throw new AssertionError("Must not parse body");
                }))
        .isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(manager, commands, imports);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void oversizedStreamStopsAtOneOverflowByteBeforeAnyTransactionOrParsing() {
    when(actors.requirePreflight(Operation.FINANCE_READING_MANAGE)).thenReturn(actor);
    var count = new AtomicInteger();
    var stream =
        new InputStream() {
          public int read() {
            count.incrementAndGet();
            return ' ';
          }
        };
    assertThatThrownBy(() ->
            handler.stageStream(
                () -> stream,
                s -> {
                  throw new AssertionError("Must not parse overflow");
                }))
        .isInstanceOf(DomainException.class);
    assertThat(count.get()).isEqualTo(5242881);
    verifyNoInteractions(manager, commands, imports);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void emptyAndMalformedUtf8BodiesFailBeforeTheWriteTransaction() {
    when(actors.requirePreflight(Operation.FINANCE_READING_MANAGE)).thenReturn(actor);
    for (var bytes : List.of(new byte[0], new byte[] {(byte) 0xc3, 0x28})) {
      assertThatThrownBy(() ->
              handler.stageStream(
                  () -> new ByteArrayInputStream(bytes),
                  s -> {
                    throw new AssertionError("Must not parse invalid transport");
                  }))
          .isInstanceOf(DomainException.class);
    }
    verifyNoInteractions(manager, commands, imports);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-002-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void freshMutationDenialAfterBodyIoRollsBackBeforeParsingOrAnyEffect() {
    var consumed = new AtomicBoolean();
    when(actors.requirePreflight(Operation.FINANCE_READING_MANAGE)).thenReturn(actor);
    when(manager.getTransaction(any()))
        .thenAnswer(i -> {
          assertThat(consumed).isTrue();
          return new SimpleTransactionStatus();
        });
    when(actors.requireMutation(Operation.FINANCE_READING_MANAGE))
        .thenThrow(new AccessDeniedException("Revoked during IO"));
    var body =
        new ByteArrayInputStream(new byte[] {65}) {
          public byte[] readNBytes(int length) throws IOException {
            consumed.set(true);
            return super.readNBytes(length);
          }
        };
    assertThatThrownBy(() ->
            handler.stageStream(
                () -> body,
                s -> {
                  throw new AssertionError("Must not parse after revocation");
                }))
        .isInstanceOf(AccessDeniedException.class);
    verify(manager).rollback(any());
    verifyNoInteractions(commands, imports);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void acceptanceUsesItsOwnPermissionBeforeOpeningTheBody() {
    when(actors.requirePreflight(Operation.FINANCE_READING_ACCEPT))
        .thenThrow(new AccessDeniedException("Denied"));
    assertThatThrownBy(() ->
            handler.acceptStream(
                () -> {
                  throw new AssertionError("Must not open");
                },
                text -> {
                  throw new AssertionError("Must not parse");
                }))
        .isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(manager, commands, imports);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void acceptanceRechecksTheSameActorAfterIoBeforeParsing() {
    when(actors.requirePreflight(Operation.FINANCE_READING_ACCEPT)).thenReturn(actor);
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(actors.requireMutation(Operation.FINANCE_READING_ACCEPT)).thenReturn(UUID.randomUUID());
    assertThatThrownBy(() ->
            handler.acceptStream(
                () -> new ByteArrayInputStream(new byte[] {65}),
                text -> {
                  throw new AssertionError("Must not parse after actor change");
                }))
        .isInstanceOf(AccessDeniedException.class);
    verify(manager).rollback(any());
    verifyNoInteractions(commands, imports);
  }
}
