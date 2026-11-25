package vn.edu.hust.dmhust.platform.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hust.probe.OpenProbeController;

/**
 * Business modules extend the platform security chain through {@link PlatformSecurityContribution}:
 * they may open named {@code /api} endpoints, never weaken the rest. CSRF stays on for the opened
 * endpoints, and everything else keeps the S1-F01 rules.
 */
@WebMvcTest(controllers = OpenProbeController.class)
@Import({
  PlatformSecurityConfig.class,
  OpenProbeController.class,
  PlatformSecurityContributionTest.OpenOneEndpoint.class
})
class PlatformSecurityContributionTest {

  @Autowired MockMvc mvc;

  @TestConfiguration
  static class OpenOneEndpoint {
    @Bean
    PlatformSecurityContribution openEndpoint() {
      return new PlatformSecurityContribution() {
        @Override
        public List<PublicEndpoint> publicEndpoints() {
          return List.of(new PublicEndpoint(HttpMethod.POST, "/api/open"));
        }
      };
    }
  }

  @Test
  void aContributedEndpointIsPublicButStillNeedsCsrf() throws Exception {
    assertThat(status(post("/api/open").with(csrf()))).isEqualTo(200);
    assertThat(status(post("/api/open"))).as("no CSRF token").isEqualTo(403);
  }

  @Test
  void everyOtherApiRouteStillRequiresAuthentication() throws Exception {
    assertThat(status(get("/api/closed"))).isEqualTo(401);
    assertThat(status(get("/api/open"))).as("only the declared method is opened").isEqualTo(401);
  }

  @Test
  void aContributionCannotOpenWildcardsOrPathsOutsideApi() {
    for (String path : List.of("/api/**", "/api/admin/*", "/actuator/env", "/login")) {
      new WebApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(
                  SecurityAutoConfiguration.class,
                  ServletWebSecurityAutoConfiguration.class,
                  JacksonAutoConfiguration.class,
                  HttpMessageConvertersAutoConfiguration.class,
                  WebMvcAutoConfiguration.class))
          .withUserConfiguration(PlatformSecurityConfig.class)
          .withBean(
              PlatformSecurityContribution.class,
              () ->
                  new PlatformSecurityContribution() {
                    @Override
                    public List<PublicEndpoint> publicEndpoints() {
                      return List.of(new PublicEndpoint(HttpMethod.GET, path));
                    }
                  })
          .run(context ->
              assertThat(context)
                  .as(path)
                  .hasFailed()
                  .getFailure()
                  .hasStackTraceContaining("public endpoint"));
    }
  }

  private int status(org.springframework.test.web.servlet.RequestBuilder request) throws Exception {
    return mvc.perform(request).andReturn().getResponse().getStatus();
  }
}
