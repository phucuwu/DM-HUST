package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.CannotCreateTransactionException;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.payment.ManagePostingCorrectionHandler;
import vn.edu.hust.dmhust.modules.finance.application.payment.ManageReceiptHandler;
import vn.edu.hust.dmhust.platform.web.GlobalExceptionHandler;

/** The two posting routes tell an outage (503) from lock contention (409, one platform code). */
class PostingAvailabilityRouteTest {
  private final ObjectMapper json = new ObjectMapper();
  private final ManageReceiptHandler receipts = mock(ManageReceiptHandler.class);
  private final ManagePostingCorrectionHandler corrections =
      mock(ManagePostingCorrectionHandler.class);

  static Stream<Arguments> failures() {
    return Stream.of(
        Arguments.of(
            new DataAccessResourceFailureException("down"), 503, "PAYMENT_POSTING_UNAVAILABLE"),
        Arguments.of(new QueryTimeoutException("slow"), 503, "PAYMENT_POSTING_UNAVAILABLE"),
        Arguments.of(
            new CannotCreateTransactionException("no connection"),
            503,
            "PAYMENT_POSTING_UNAVAILABLE"),
        Arguments.of(
            new CannotAcquireLockException("busy"), 409, GlobalExceptionHandler.CONTENTION_CODE));
  }

  @ParameterizedTest
  @MethodSource("failures")
  @Tag("AC-S2-F16-004-01")
  @Tag("BR-S2-PAY-01")
  void confirmationSeparatesOutageFromContention(RuntimeException failure, int status, String code)
      throws Exception {
    when(receipts.confirm(any(), any())).thenThrow(failure);
    expect(
        perform(
            "/api/finance/payment-claims/" + UUID.randomUUID() + "/confirm",
            Map.of("requestId", UUID.randomUUID(), "exceptionId", UUID.randomUUID())),
        status,
        code);
  }

  @ParameterizedTest
  @MethodSource("failures")
  @Tag("AC-S2-F16-005-02")
  @Tag("BR-S2-PAY-01")
  void correctionSeparatesOutageFromContention(RuntimeException failure, int status, String code)
      throws Exception {
    when(corrections.correct(any(), any(), any(), any())).thenThrow(failure);
    expect(
        perform(
            "/api/finance/postings/" + UUID.randomUUID() + "/correct",
            Map.of("requestId", UUID.randomUUID(), "reason", "Wrong invoice")),
        status,
        code);
  }

  private MockHttpServletResponse perform(String path, Map<String, Object> body) throws Exception {
    var mvc =
        MockMvcBuilders.standaloneSetup(
                new FinanceReceiptReviewController(receipts, json),
                new FinancePostingCorrectionController(corrections, json))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
    return mvc.perform(
            post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(body)))
        .andReturn()
        .getResponse();
  }

  private void expect(MockHttpServletResponse response, int status, String code) throws Exception {
    assertThat(response.getStatus()).isEqualTo(status);
    assertThat(response.getContentAsString()).contains(code).doesNotContain("down", "busy", "slow");
    if (status == 503) assertThat(response.getHeader("Cache-Control")).contains("no-store");
  }
}
