package vn.edu.hust.dmhust.platform.observability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.platform.security.PlatformSecurityConfig;
import vn.edu.hust.dmhust.platform.web.GlobalExceptionHandler;

/**
 * Verifies {@link RequestCorrelationFilter} runs before {@link PlatformSecurityConfig} so security
 * rejections, normal responses, and unhandled exceptions all echo correlation headers and clear
 * MDC.
 */
@WebMvcTest(controllers = RequestCorrelationWebTest.CorrelationProbeController.class)
@Import({
  PlatformSecurityConfig.class,
  RequestCorrelationConfig.class,
  GlobalExceptionHandler.class,
  RequestCorrelationWebTest.CorrelationProbeController.class
})
class RequestCorrelationWebTest {

  @Autowired MockMvc mvc;

  @AfterEach
  void clearMdc() {
    MDC.clear();
  }

  @Test
  @Tag("AC-S1-F01-009-04")
  void unauthenticated401ResponseEchoesCorrelationHeadersAndClearsMdc() throws Exception {
    MockHttpServletResponse response =
        mvc.perform(
                get("/api/test-correlation/ok")
                    .header(RequestCorrelationFilter.REQUEST_ID_HEADER, "req-unauth-1")
                    .header(RequestCorrelationFilter.TRACE_ID_HEADER, "trace-unauth-1"))
            .andReturn()
            .getResponse();

    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(response.getHeader(RequestCorrelationFilter.REQUEST_ID_HEADER))
        .isEqualTo("req-unauth-1");
    assertThat(response.getHeader(RequestCorrelationFilter.TRACE_ID_HEADER))
        .isEqualTo("trace-unauth-1");
    assertThat(MDC.get(RequestCorrelationFilter.MDC_REQUEST_ID)).isNull();
    assertThat(MDC.get(RequestCorrelationFilter.MDC_TRACE_ID)).isNull();
  }

  @Test
  @Tag("AC-S1-F01-009-04")
  void csrfRejected403ResponseEchoesGeneratedFallbackHeaders() throws Exception {
    MockHttpServletResponse response =
        mvc.perform(post("/api/test-correlation/mutate").with(user("probe")))
            .andReturn()
            .getResponse();

    assertThat(response.getStatus()).isEqualTo(403);
    String requestId = response.getHeader(RequestCorrelationFilter.REQUEST_ID_HEADER);
    String traceId = response.getHeader(RequestCorrelationFilter.TRACE_ID_HEADER);
    assertThat(UUID.fromString(requestId)).isNotNull();
    assertThat(UUID.fromString(traceId)).isNotNull();
    assertThat(MDC.get(RequestCorrelationFilter.MDC_REQUEST_ID)).isNull();
    assertThat(MDC.get(RequestCorrelationFilter.MDC_TRACE_ID)).isNull();
  }

  @Test
  @Tag("AC-S1-F01-009-04")
  void authenticatedRequestPropagatesMdcToControllerAndClearsAfterward() throws Exception {
    MockHttpServletResponse response =
        mvc.perform(
                get("/api/test-correlation/ok")
                    .with(user("probe"))
                    .header(RequestCorrelationFilter.REQUEST_ID_HEADER, "req-ok-42")
                    .header(RequestCorrelationFilter.TRACE_ID_HEADER, "trace-ok-42"))
            .andReturn()
            .getResponse();

    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(response.getContentAsString()).isEqualTo("req-ok-42|trace-ok-42");
    assertThat(response.getHeader(RequestCorrelationFilter.REQUEST_ID_HEADER))
        .isEqualTo("req-ok-42");
    assertThat(response.getHeader(RequestCorrelationFilter.TRACE_ID_HEADER))
        .isEqualTo("trace-ok-42");
    assertThat(MDC.get(RequestCorrelationFilter.MDC_REQUEST_ID)).isNull();
    assertThat(MDC.get(RequestCorrelationFilter.MDC_TRACE_ID)).isNull();
  }

  @Test
  @Tag("AC-S1-F01-009-04")
  void unhandledException500EchoesCorrelationHeadersAndClearsMdc() throws Exception {
    MockHttpServletResponse response =
        mvc.perform(
                get("/api/test-correlation/boom")
                    .with(user("probe"))
                    .header(RequestCorrelationFilter.REQUEST_ID_HEADER, "req-boom-9")
                    .header(RequestCorrelationFilter.TRACE_ID_HEADER, "trace-boom-9"))
            .andReturn()
            .getResponse();

    assertThat(response.getStatus()).isEqualTo(500);
    assertThat(response.getHeader(RequestCorrelationFilter.REQUEST_ID_HEADER))
        .isEqualTo("req-boom-9");
    assertThat(response.getHeader(RequestCorrelationFilter.TRACE_ID_HEADER))
        .isEqualTo("trace-boom-9");
    assertThat(MDC.get(RequestCorrelationFilter.MDC_REQUEST_ID)).isNull();
    assertThat(MDC.get(RequestCorrelationFilter.MDC_TRACE_ID)).isNull();
  }

  @RestController
  @RequestMapping("/api/test-correlation")
  static class CorrelationProbeController {

    @GetMapping("/ok")
    String ok() {
      return MDC.get(RequestCorrelationFilter.MDC_REQUEST_ID)
          + "|"
          + MDC.get(RequestCorrelationFilter.MDC_TRACE_ID);
    }

    @PostMapping("/mutate")
    String mutate() {
      return "ok";
    }

    @GetMapping("/boom")
    String boom() {
      throw new IllegalStateException("probe failure");
    }
  }
}
