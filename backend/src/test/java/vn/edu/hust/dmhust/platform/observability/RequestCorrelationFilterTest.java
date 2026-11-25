package vn.edu.hust.dmhust.platform.observability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletException;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestCorrelationFilterTest {

  private final RequestCorrelationFilter filter = new RequestCorrelationFilter();

  @AfterEach
  void clearMdc() {
    MDC.clear();
  }

  @Test
  void validIncomingHeadersPropagateToMdcAndResponse() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/items");
    request.addHeader(RequestCorrelationFilter.REQUEST_ID_HEADER, "req-123_abc.45");
    request.addHeader(RequestCorrelationFilter.TRACE_ID_HEADER, "trace-987_xyz.01");
    MockHttpServletResponse response = new MockHttpServletResponse();

    AtomicReference<String> seenRequestId = new AtomicReference<>();
    AtomicReference<String> seenTraceId = new AtomicReference<>();

    filter.doFilter(
        request,
        response,
        (req, res) -> {
          seenRequestId.set(MDC.get(RequestCorrelationFilter.MDC_REQUEST_ID));
          seenTraceId.set(MDC.get(RequestCorrelationFilter.MDC_TRACE_ID));
        });

    assertThat(seenRequestId.get()).isEqualTo("req-123_abc.45");
    assertThat(seenTraceId.get()).isEqualTo("trace-987_xyz.01");
    assertThat(response.getHeader(RequestCorrelationFilter.REQUEST_ID_HEADER))
        .isEqualTo("req-123_abc.45");
    assertThat(response.getHeader(RequestCorrelationFilter.TRACE_ID_HEADER))
        .isEqualTo("trace-987_xyz.01");
    assertThat(MDC.get(RequestCorrelationFilter.MDC_REQUEST_ID)).isNull();
    assertThat(MDC.get(RequestCorrelationFilter.MDC_TRACE_ID)).isNull();
  }

  @Test
  void missingHeadersGenerateUuidFallbacks() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/items");
    MockHttpServletResponse response = new MockHttpServletResponse();

    AtomicReference<String> seenRequestId = new AtomicReference<>();
    AtomicReference<String> seenTraceId = new AtomicReference<>();

    filter.doFilter(
        request,
        response,
        (req, res) -> {
          seenRequestId.set(MDC.get(RequestCorrelationFilter.MDC_REQUEST_ID));
          seenTraceId.set(MDC.get(RequestCorrelationFilter.MDC_TRACE_ID));
        });

    assertThat(seenRequestId.get()).isNotBlank();
    assertThat(seenTraceId.get()).isNotBlank();
    assertThat(UUID.fromString(seenRequestId.get())).isNotNull();
    assertThat(UUID.fromString(seenTraceId.get())).isNotNull();
    assertThat(response.getHeader(RequestCorrelationFilter.REQUEST_ID_HEADER))
        .isEqualTo(seenRequestId.get());
    assertThat(response.getHeader(RequestCorrelationFilter.TRACE_ID_HEADER))
        .isEqualTo(seenTraceId.get());
    assertThat(MDC.get(RequestCorrelationFilter.MDC_REQUEST_ID)).isNull();
    assertThat(MDC.get(RequestCorrelationFilter.MDC_TRACE_ID)).isNull();
  }

  @Test
  void invalidOrOversizedHeadersAreReplacedWithUuidFallbacks() throws Exception {
    String oversized = "a".repeat(RequestCorrelationFilter.MAX_ID_LENGTH + 1);
    String injection = "req-1\r\nInjected: bad";

    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/items");
    request.addHeader(RequestCorrelationFilter.REQUEST_ID_HEADER, oversized);
    request.addHeader(RequestCorrelationFilter.TRACE_ID_HEADER, injection);
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain());

    String responseRequestId = response.getHeader(RequestCorrelationFilter.REQUEST_ID_HEADER);
    String responseTraceId = response.getHeader(RequestCorrelationFilter.TRACE_ID_HEADER);
    assertThat(responseRequestId).isNotEqualTo(oversized);
    assertThat(responseTraceId).isNotEqualTo(injection);
    assertThat(UUID.fromString(responseRequestId)).isNotNull();
    assertThat(UUID.fromString(responseTraceId)).isNotNull();
  }

  @Test
  void redispatchesKeepGeneratedIdsAndScopeMdcToEachDispatch() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/items");
    MockHttpServletResponse response = new MockHttpServletResponse();
    filter.doFilter(request, response, new MockFilterChain());
    String requestId = response.getHeader(RequestCorrelationFilter.REQUEST_ID_HEADER);
    String traceId = response.getHeader(RequestCorrelationFilter.TRACE_ID_HEADER);

    for (DispatcherType type : new DispatcherType[] {DispatcherType.ASYNC, DispatcherType.ERROR}) {
      request.setDispatcherType(type);
      if (type == DispatcherType.ERROR) {
        request.setAttribute(RequestDispatcher.ERROR_REQUEST_URI, "/api/items");
      }
      MockHttpServletResponse dispatchedResponse = new MockHttpServletResponse();
      filter.doFilter(
          request,
          dispatchedResponse,
          (req, res) -> {
            assertThat(MDC.get(RequestCorrelationFilter.MDC_REQUEST_ID)).isEqualTo(requestId);
            assertThat(MDC.get(RequestCorrelationFilter.MDC_TRACE_ID)).isEqualTo(traceId);
          });
      assertThat(dispatchedResponse.getHeader(RequestCorrelationFilter.REQUEST_ID_HEADER))
          .isEqualTo(requestId);
      assertThat(dispatchedResponse.getHeader(RequestCorrelationFilter.TRACE_ID_HEADER))
          .isEqualTo(traceId);
      assertThat(MDC.get(RequestCorrelationFilter.MDC_REQUEST_ID)).isNull();
      assertThat(MDC.get(RequestCorrelationFilter.MDC_TRACE_ID)).isNull();
    }
  }

  @Test
  void mdcIsRestoredAndClearedWhenDownstreamThrows() {
    MDC.put(RequestCorrelationFilter.MDC_REQUEST_ID, "outer-req");
    MDC.put("unrelatedKey", "keep-me");

    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/boom");
    request.addHeader(RequestCorrelationFilter.REQUEST_ID_HEADER, "inner-req");
    request.addHeader(RequestCorrelationFilter.TRACE_ID_HEADER, "inner-trace");
    MockHttpServletResponse response = new MockHttpServletResponse();

    assertThatThrownBy(() ->
            filter.doFilter(
                request,
                response,
                (req, res) -> {
                  throw new ServletException("boom");
                }))
        .isInstanceOf(ServletException.class);

    assertThat(MDC.get(RequestCorrelationFilter.MDC_REQUEST_ID)).isEqualTo("outer-req");
    assertThat(MDC.get(RequestCorrelationFilter.MDC_TRACE_ID)).isNull();
    assertThat(MDC.get("unrelatedKey")).isEqualTo("keep-me");
    assertThat(response.getHeader(RequestCorrelationFilter.REQUEST_ID_HEADER))
        .isEqualTo("inner-req");
    assertThat(response.getHeader(RequestCorrelationFilter.TRACE_ID_HEADER))
        .isEqualTo("inner-trace");
  }
}
