package vn.edu.hust.dmhust.modules.finance.application.billing;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MonthResultReadRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.DomainException;

class ReadMonthResultHandlerTest {
  private final FinanceActorGuard actors = mock(FinanceActorGuard.class);
  private final MonthResultReadRepository results = mock(MonthResultReadRepository.class);
  private final ReadMonthResultHandler reader =
      new ReadMonthResultHandler(actors, results, JsonMapper.builder().build());

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void permissionPrecedesScopeParsingAndLookup() {
    doThrow(new AccessDeniedException("Denied"))
        .when(actors)
        .requireRead(Operation.FINANCE_BILLING_READ);
    assertThatThrownBy(() ->
            reader.detail(() -> {
              throw new AssertionError("No parse");
            }))
        .isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(results);
  }

  @Test
  @Tag("AC-S2-F15-006-04")
  void unknownResultIsNotFabricatedAsNoCharge() {
    var id = UUID.randomUUID();
    when(results.find(id)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> reader.detail(() -> id)).isInstanceOf(DomainException.class);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void historyAlsoDeniesBeforeParsing() {
    doThrow(new AccessDeniedException("Denied"))
        .when(actors)
        .requireRead(Operation.FINANCE_BILLING_READ);
    assertThatThrownBy(() ->
            reader.history(() -> {
              throw new AssertionError("No parse");
            }))
        .isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(results);
  }

  private MonthResultReadRepository.Current current(
      UUID id, String state, String coverage, Optional<UUID> invoice) {
    var revision =
        new MonthResultReadRepository.Revision(
            UUID.randomUUID(),
            1,
            state,
            "{}",
            coverage,
            java.time.Instant.EPOCH,
            UUID.randomUUID(),
            null);
    return new MonthResultReadRepository.Current(
        id, UUID.randomUUID(), java.time.LocalDate.of(2026, 12, 1), state, 1, invoice, revision);
  }

  @Test
  @Tag("AC-S2-F15-006-04")
  void completenessIsAnExplicitStoredFactNotAStateGuessOrDefault() {
    var id = UUID.randomUUID();
    for (var coverage :
        List.of(
            "{}",
            "{\"complete\":null}",
            "{\"complete\":true,\"reasons\":false}",
            "{\"complete\":false,\"reasons\":[]}",
            "{\"complete\":true,\"reasons\":[\"UNKNOWN\"]}",
            "{\"complete\":\"true\"}",
            "null")) {
      when(results.find(id))
          .thenReturn(Optional.of(current(id, "PREVIEW", coverage, Optional.empty())));
      assertThatIllegalStateException().isThrownBy(() -> reader.detail(() -> id));
    }
    when(results.find(id))
        .thenReturn(Optional.of(current(id, "PREVIEW", "{\"complete\":false}", Optional.empty())));
    assertThat(reader.detail(() -> id).complete()).isFalse();
    when(results.find(id))
        .thenReturn(Optional.of(current(id, "NO_CHARGE", "{\"complete\":true}", Optional.empty())));
    assertThat(reader.detail(() -> id).complete()).isTrue();
    when(results.find(id))
        .thenReturn(Optional.of(current(id, "ISSUED", "{\"complete\":true}", Optional.empty())));
    assertThatIllegalStateException().isThrownBy(() -> reader.detail(() -> id));
    when(results.find(id))
        .thenReturn(
            Optional.of(
                current(id, "NO_CHARGE", "{\"complete\":true}", Optional.of(UUID.randomUUID()))));
    assertThatIllegalStateException().isThrownBy(() -> reader.detail(() -> id));
  }

  @Test
  @Tag("AC-S2-F15-006-04")
  @Tag("AC-S2-F15-007-01")
  void reopenedPreviewPreservesItsOriginalInvoiceWithoutClaimingSourceCompleteness() {
    var id = UUID.randomUUID();
    var original = UUID.randomUUID();
    when(results.find(id))
        .thenReturn(
            Optional.of(
                current(
                    id,
                    "PREVIEW",
                    "{\"complete\":false,\"reasons\":[\"REVISION_MISMATCH\"]}",
                    Optional.of(original))));
    var detail = reader.detail(() -> id);
    assertThat(detail.complete()).isFalse();
    assertThat(detail.current().state()).isEqualTo("PREVIEW");
    assertThat(detail.current().originalInvoiceId()).contains(original);
  }
}
