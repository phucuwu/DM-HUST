package vn.edu.hust.dmhust.modules.finance.application.meter;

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
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

class ManageMeterCatalogBodyTest {
  private final FinanceActorGuard actors = mock(FinanceActorGuard.class);
  private final ManageMeterHandler meters = mock(ManageMeterHandler.class);
  private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
  private final ManageMeterCatalogHandler handler =
      new ManageMeterCatalogHandler(manager, actors, meters);

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-002-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void deniedMeterPreflightNeverOpensTheBodyOrStartsAWrite() {
    when(actors.requirePreflight(Operation.FINANCE_METER_MANAGE))
        .thenThrow(new AccessDeniedException("Denied"));
    assertThatThrownBy(() ->
            handler.createStream(
                () -> {
                  throw new AssertionError("Must not open source");
                },
                s -> {
                  throw new AssertionError("Must not parse");
                }))
        .isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(manager, meters);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-002-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void meterRevocationAfterBoundedIoRollsBackBeforeParsingOrPersistence() {
    var consumed = new AtomicBoolean();
    when(actors.requirePreflight(Operation.FINANCE_METER_MANAGE)).thenReturn(UUID.randomUUID());
    when(manager.getTransaction(any()))
        .thenAnswer(i -> {
          assertThat(consumed).isTrue();
          return new SimpleTransactionStatus();
        });
    when(actors.requireMutation(Operation.FINANCE_METER_MANAGE))
        .thenThrow(new AccessDeniedException("Revoked"));
    var source =
        new ByteArrayInputStream(new byte[] {65}) {
          public byte[] readNBytes(int size) throws IOException {
            consumed.set(true);
            return super.readNBytes(size);
          }
        };
    assertThatThrownBy(() ->
            handler.createStream(
                () -> source,
                s -> {
                  throw new AssertionError("Must not parse");
                }))
        .isInstanceOf(AccessDeniedException.class);
    verify(manager).rollback(any());
    verifyNoInteractions(meters);
  }
}
