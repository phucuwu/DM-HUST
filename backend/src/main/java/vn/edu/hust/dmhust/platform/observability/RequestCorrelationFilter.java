package vn.edu.hust.dmhust.platform.observability;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Early servlet filter that propagates sanitized, bounded {@code X-Request-Id} and {@code
 * X-Trace-Id} headers into SLF4J MDC and response headers, generating UUID fallbacks when absent or
 * invalid.
 */
// TRACE: US-S1-F01-009 AC-S1-F01-009-04
public final class RequestCorrelationFilter extends OncePerRequestFilter {

  public static final String REQUEST_ID_HEADER = "X-Request-Id";
  public static final String TRACE_ID_HEADER = "X-Trace-Id";
  public static final String MDC_REQUEST_ID = "requestId";
  public static final String MDC_TRACE_ID = "traceId";
  public static final int MAX_ID_LENGTH = 64;

  private static final Pattern ALLOWED_ID =
      Pattern.compile("^[A-Za-z0-9._-]{1," + MAX_ID_LENGTH + "}$");

  private static final String REQUEST_ATTRIBUTE =
      RequestCorrelationFilter.class.getName() + ".requestId";
  private static final String TRACE_ATTRIBUTE =
      RequestCorrelationFilter.class.getName() + ".traceId";

  @Override
  protected boolean shouldNotFilterAsyncDispatch() {
    return false;
  }

  @Override
  protected boolean shouldNotFilterErrorDispatch() {
    return false;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    String requestId = resolveForRequest(request, REQUEST_ATTRIBUTE, REQUEST_ID_HEADER);
    String traceId = resolveForRequest(request, TRACE_ATTRIBUTE, TRACE_ID_HEADER);

    String previousRequestId = MDC.get(MDC_REQUEST_ID);
    String previousTraceId = MDC.get(MDC_TRACE_ID);

    MDC.put(MDC_REQUEST_ID, requestId);
    MDC.put(MDC_TRACE_ID, traceId);
    response.setHeader(REQUEST_ID_HEADER, requestId);
    response.setHeader(TRACE_ID_HEADER, traceId);

    try {
      filterChain.doFilter(request, response);
    } finally {
      restoreOrRemove(MDC_REQUEST_ID, previousRequestId);
      restoreOrRemove(MDC_TRACE_ID, previousTraceId);
    }
  }

  private static String resolveForRequest(
      HttpServletRequest request, String attribute, String header) {
    if (request.getAttribute(attribute) instanceof String existing) {
      return existing;
    }
    String resolved = resolveOrGenerate(request.getHeader(header));
    request.setAttribute(attribute, resolved);
    return resolved;
  }

  private static String resolveOrGenerate(String rawHeader) {
    if (rawHeader == null) {
      return UUID.randomUUID().toString();
    }
    String trimmed = rawHeader.trim();
    if (ALLOWED_ID.matcher(trimmed).matches()) {
      return trimmed;
    }
    return UUID.randomUUID().toString();
  }

  private static void restoreOrRemove(String key, String previousValue) {
    if (previousValue == null) {
      MDC.remove(key);
    } else {
      MDC.put(key, previousValue);
    }
  }
}
