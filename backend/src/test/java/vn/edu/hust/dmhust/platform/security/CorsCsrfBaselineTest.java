package vn.edu.hust.dmhust.platform.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.cors.CorsConfigurationSource;

/**
 * AC-S1-F01-008-05 and 008-06: no permissive cross-origin policy, and CSRF on every unsafe method.
 * An allowlist is configured, so the test proves that a listed origin does not open the door to an
 * unlisted one.
 */
@WebMvcTest(properties = "dms.cors.allowed-origins=http://localhost:5173")
@Import({PlatformSecurityConfig.class, CorsCsrfBaselineTest.Probe.class})
class CorsCsrfBaselineTest {

  private static final String EVIL = "https://evil.example";

  @Autowired MockMvc mvc;

  @BeforeEach
  void reset() {
    Probe.CALLS.set(0);
  }

  @Test
  @Tag("AC-S1-F01-008-05")
  void anArbitraryOriginGetsNoAllowOriginHeader() throws Exception {
    for (MockHttpServletRequestBuilder request :
        List.of(
            get("/api/anything"),
            get("/api/anything").with(user("probe")),
            get("/v3/api-docs"),
            options("/api/anything").header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"),
            options("/v3/api-docs").header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))) {
      MockHttpServletResponse response =
          mvc.perform(request.header(HttpHeaders.ORIGIN, EVIL)).andReturn().getResponse();
      assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isNull();
      assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS)).isNull();
    }
  }

  @Test
  @Tag("AC-S1-F01-008-06")
  void unsafeMethodsWithoutACsrfTokenAreRejectedBeforeAnyHandler() throws Exception {
    List<Function<String, MockHttpServletRequestBuilder>> methods =
        List.of(
            MockMvcRequestBuilders::post,
            MockMvcRequestBuilders::put,
            MockMvcRequestBuilders::patch,
            MockMvcRequestBuilders::delete);
    int requests = 0;
    for (Function<String, MockHttpServletRequestBuilder> method : methods) {
      // Unauthenticated, and authenticated: CSRF must stop both. A builder is mutable, so each
      // request gets its own.
      for (MockHttpServletRequestBuilder r :
          List.of(
              method.apply("/api/anything"), method.apply("/api/anything").with(user("probe")))) {
        int status = mvc.perform(r).andReturn().getResponse().getStatus();
        assertThat(status).isIn(401, 403);
        requests++;
      }
    }
    assertThat(requests).isEqualTo(8);
    assertThat(Probe.CALLS).hasValue(0);
    // The probe is reachable at all, so a zero count means CSRF stopped the requests.
    mvc.perform(get("/api/anything").with(user("probe")));
    assertThat(Probe.CALLS).hasValue(1);
  }

  @Test
  @Tag("AC-S1-F01-008-06")
  void aMissingCsrfTokenIsReportedAsCsrfInvalid() throws Exception {
    MockHttpServletResponse response =
        mvc.perform(post("/api/anything").with(user("probe"))).andReturn().getResponse();

    assertThat(response.getStatus()).isEqualTo(403);
    assertThat(response.getContentAsString())
        .isEqualTo(
            "{\"success\":false,\"data\":null,\"error\":{\"code\":\"CSRF_INVALID\","
                + "\"message\":\"The CSRF token is missing or invalid.\",\"details\":[]}}");
  }

  @Test
  @Tag("AC-S1-F01-008-05")
  void aWildcardOriginStopsStartup() {
    for (String origins : List.of("*", "http://localhost:5173,*", "https://*.example")) {
      new ApplicationContextRunner()
          .withUserConfiguration(CorsPolicyConfiguration.class)
          .withPropertyValues("dms.cors.allowed-origins=" + origins)
          .run(context ->
              assertThat(context)
                  .as(origins)
                  .hasFailed()
                  .getFailure()
                  .hasStackTraceContaining("DMS_CORS_ALLOWED_ORIGINS"));
    }
  }

  @Test
  @Tag("AC-S1-F01-008-05")
  void anEmptyAllowlistGivesNoCorsConfigurationAtAll() {
    new ApplicationContextRunner()
        .withUserConfiguration(CorsPolicyConfiguration.class)
        .withPropertyValues("dms.cors.allowed-origins=")
        .run(context -> {
          MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/anything");
          request.addHeader(HttpHeaders.ORIGIN, "http://localhost:5173");
          assertThat(context.getBean(CorsConfigurationSource.class).getCorsConfiguration(request))
              .isNull();
        });
  }

  /** Counts calls, so the test can prove no handler ran. */
  @RestController
  static class Probe {
    static final AtomicInteger CALLS = new AtomicInteger();

    @RequestMapping("/api/anything")
    String anything() {
      CALLS.incrementAndGet();
      return "reached";
    }
  }
}
