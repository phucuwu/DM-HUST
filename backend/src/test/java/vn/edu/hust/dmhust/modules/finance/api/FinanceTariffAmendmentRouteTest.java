package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import java.io.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.tariff.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.web.GlobalExceptionHandler;

/**
 * Actual controller/facade unit seam; does not prove cookies, PostgreSQL or transaction atomicity.
 */
class FinanceTariffAmendmentRouteTest {
  private final UUID actor = UUID.randomUUID(),
      tariff = UUID.randomUUID(),
      requestId = UUID.randomUUID(),
      correction = UUID.randomUUID(),
      evidence = UUID.randomUUID(),
      assignment = UUID.randomUUID();
  private final FinanceActorGuard actors = mock(FinanceActorGuard.class);
  private final ManageTariffHandler commands = mock(ManageTariffHandler.class);
  private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
  private final ObjectMapper json = new ObjectMapper();
  private MockMvc mvc;
  private ManageTariffResourceHandler writes;

  @BeforeEach
  void setup() {
    doReturn(actor).when(actors).requirePreflight(Operation.FINANCE_TARIFF_MANAGE);
    when(actors.requireMutation(Operation.FINANCE_TARIFF_MANAGE)).thenReturn(actor);
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    writes = new ManageTariffResourceHandler(manager, actors, commands);
    mvc =
        MockMvcBuilders.standaloneSetup(
                new FinanceTariffController(mock(ReadTariffDirectoryHandler.class), writes, json))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated("unit-Finance", null, List.of()));
  }

  @AfterEach
  void cleanup() {
    SecurityContextHolder.clearContext();
  }

  private String body(String action, String price) throws Exception {
    var fields = new LinkedHashMap<String, Object>();
    fields.put("requestId", requestId.toString());
    fields.put("expectedRevision", "1");
    fields.put("sourceCorrectionId", correction.toString());
    fields.put("action", action);
    fields.put("unitPrice", price);
    fields.put("reason", "Synthetic future tariff amendment");
    fields.put("evidenceReference", evidence.toString());
    return json.writeValueAsString(fields);
  }

  private String path() {
    return "/api/finance/utility-tariffs/" + tariff + "/amendments";
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void offeredFutureAmendmentRouteUsesTheExistingExactCommandAndTariffShape() throws Exception {
    when(commands.amendFuture(
            actor,
            requestId,
            tariff,
            1,
            correction,
            false,
            BigDecimal.ZERO,
            evidence,
            "Synthetic future tariff amendment"))
        .thenReturn(
            new ManageTariffHandler.Outcome(
                tariff,
                new UtilityTariff.Rate(
                    assignment,
                    Meter.Utility.WATER,
                    LocalDate.of(2027, 2, 1),
                    BigDecimal.ZERO,
                    2,
                    false)));
    var response =
        mvc.perform(
                post(path()).contentType("application/json").content(body("SUPERSEDE_FUTURE", "0")))
            .andReturn()
            .getResponse();
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
    var data = json.readTree(response.getContentAsString()).get("data");
    assertThat(data.get("unitPrice").asText()).isEqualTo("0");
    assertThat(data.get("revision").asText()).isEqualTo("2");
    assertThat(data.get("cancelled").asBoolean()).isFalse();
    verify(commands)
        .amendFuture(
            actor,
            requestId,
            tariff,
            1,
            correction,
            false,
            BigDecimal.ZERO,
            evidence,
            "Synthetic future tariff amendment");
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-003-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void amendmentDenialPrecedesMalformedPathAndBodyParsing() throws Exception {
    when(actors.requirePreflight(Operation.FINANCE_TARIFF_MANAGE))
        .thenThrow(new AccessDeniedException("Synthetic denial"));
    var response =
        mvc.perform(
                post("/api/finance/utility-tariffs/bad/amendments")
                    .contentType("application/json")
                    .content("{"))
            .andReturn()
            .getResponse();
    assertThat(response.getStatus()).isEqualTo(403);
    verifyNoInteractions(manager, commands);
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void effectiveCorrectionIsNotRoutedThroughTheFutureOnlyCommand() throws Exception {
    var response =
        mvc.perform(
                post(path())
                    .contentType("application/json")
                    .content(body("CORRECT_EFFECTIVE", "1")))
            .andReturn()
            .getResponse();
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(409);
    assertThat(response.getContentAsString()).contains("TARIFF_CONFLICT");
    verifyNoInteractions(commands);
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void cancellationRequiresExplicitNullAndReturnsTheExistingCancellationShape() throws Exception {
    when(commands.amendFuture(
            actor,
            requestId,
            tariff,
            1,
            correction,
            true,
            null,
            evidence,
            "Synthetic future tariff amendment"))
        .thenReturn(
            new ManageTariffHandler.Outcome(
                tariff,
                new UtilityTariff.Rate(
                    assignment,
                    Meter.Utility.WATER,
                    LocalDate.of(2027, 2, 1),
                    BigDecimal.TEN,
                    2,
                    true)));
    var response =
        mvc.perform(
                post(path()).contentType("application/json").content(body("CANCEL_FUTURE", null)))
            .andReturn()
            .getResponse();
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
    var data = json.readTree(response.getContentAsString()).get("data");
    assertThat(data.get("cancelled").asBoolean()).isTrue();
    assertThat(data.get("unitPrice").isNull()).isTrue();
    clearInvocations(commands);
    assertThat(
            mvc.perform(
                    post(path())
                        .contentType("application/json")
                        .content(body("CANCEL_FUTURE", "0")))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(400);
    verifyNoInteractions(commands);
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void closedExactInputRejectsUnknownDuplicateAndNonStringDecimalFields() throws Exception {
    var valid = body("SUPERSEDE_FUTURE", "0");
    for (var invalid :
        List.of(
            valid.replace("\"unitPrice\":\"0\"", "\"unitPrice\":0"),
            valid.substring(0, valid.length() - 1) + ",\"extra\":true}",
            valid.substring(0, valid.length() - 1) + ",\"action\":\"CANCEL_FUTURE\"}",
            body("SUPERSEDE_FUTURE", "1e3"),
            body("SUPERSEDE_FUTURE", "0.0000001"),
            body("SUPERSEDE_FUTURE", null),
            valid.replace(
                "\"expectedRevision\":\"1\"", "\"expectedRevision\":\"9223372036854775808\""))) {
      var response =
          mvc.perform(post(path()).contentType("application/json").content(invalid))
              .andReturn()
              .getResponse();
      assertThat(response.getStatus()).as(invalid).isEqualTo(400);
    }
    verifyNoInteractions(commands);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-003-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void deniedStreamStaysUnreadAndFreshActorChangeRejectsBeforeParsing() {
    when(actors.requirePreflight(Operation.FINANCE_TARIFF_MANAGE))
        .thenThrow(new AccessDeniedException("Denied"));
    assertThatThrownBy(() ->
            writes.amendStream(
                () -> {
                  throw new AssertionError("Denied body must stay unopened");
                },
                text -> {
                  throw new AssertionError("Denied body must stay unparsed");
                }))
        .isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(manager, commands);
    doReturn(actor).when(actors).requirePreflight(Operation.FINANCE_TARIFF_MANAGE);
    when(actors.requireMutation(Operation.FINANCE_TARIFF_MANAGE)).thenReturn(UUID.randomUUID());
    assertThatThrownBy(() ->
            writes.amendStream(
                () -> new ByteArrayInputStream(new byte[] {65}),
                text -> {
                  throw new AssertionError("Changed actor must not parse");
                }))
        .isInstanceOf(AccessDeniedException.class);
    verify(manager).rollback(any());
    verifyNoInteractions(commands);
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void repositoryTranslatedStaleAmendmentUsesTheDeclaredRevisionConflict() throws Exception {
    when(commands.amendFuture(
            actor,
            requestId,
            tariff,
            1,
            correction,
            false,
            BigDecimal.ZERO,
            evidence,
            "Synthetic future tariff amendment"))
        .thenThrow(
            new org.springframework.dao.InvalidDataAccessApiUsageException(
                "Translated",
                new IllegalArgumentException(
                    "Stale tariff or unmatched retained correction origin")));
    var response =
        mvc.perform(
                post(path()).contentType("application/json").content(body("SUPERSEDE_FUTURE", "0")))
            .andReturn()
            .getResponse();
    assertThat(response.getStatus()).isEqualTo(409);
    assertThat(response.getContentAsString())
        .contains("REVISION_CONFLICT")
        .doesNotContain("Translated");
  }
}
