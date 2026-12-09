package vn.edu.hust.dmhust.modules.identity.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.platform.security.PlatformSecurityConfig;
import vn.edu.hust.dmhust.platform.web.GlobalExceptionHandler;

/** SD-06: exactly these identity error codes, with these statuses, in the S1-F01 envelope. */
@WebMvcTest(controllers = IdentityErrorCodeTest.Thrower.class)
@Import({
  PlatformSecurityConfig.class,
  GlobalExceptionHandler.class,
  IdentityErrorCodeTest.Thrower.class
})
class IdentityErrorCodeTest {

  /** SD-06 table, research Part A. */
  static final Map<String, Integer> SD06 = new LinkedHashMap<>();

  static {
    SD06.put("AUTH_INVALID_CREDENTIALS", 401);
    SD06.put("ACCOUNT_NOT_ELIGIBLE", 403);
    SD06.put("AUTH_REQUIRED", 401);
    SD06.put("PASSWORD_CHANGE_REQUIRED", 403);
    SD06.put("PROFILE_NOT_APPROVED", 403);
    SD06.put("FORBIDDEN", 403);
    SD06.put("CSRF_INVALID", 403);
    SD06.put("VALIDATION_FAILED", 400);
    SD06.put("EMAIL_ALREADY_USED", 409);
    SD06.put("STUDENT_ID_TAKEN", 409);
    SD06.put("PROFILE_VERSION_CONFLICT", 409);
    SD06.put("PROFILE_STATE_CONFLICT", 409);
    SD06.put("LAST_ADMINISTRATOR", 409);
    // S2-F12 slice S5: an unusable recovery link (contracts/http-api.md N-5, N-7).
    SD06.put("LINK_UNUSABLE", 409);
    // S2-F12 slice S10: Google linking and sign-in (contracts/http-api.md N-8, N-9).
    SD06.put("GOOGLE_NOT_CONFIGURED", 409);
    SD06.put("GOOGLE_ALREADY_LINKED", 409);
    SD06.put("RATE_LIMITED", 429);
  }

  @RestController
  static class Thrower {
    @GetMapping("/api/test/throw/{code}")
    String fail(@PathVariable String code) {
      IdentityErrorCode error = IdentityErrorCode.valueOf(code);
      if (error == IdentityErrorCode.RATE_LIMITED) {
        throw IdentityErrorCode.rateLimited(Duration.ofSeconds(42));
      }
      throw error.toException();
    }
  }

  @Autowired MockMvc mvc;

  @Test
  void theCodesAreExactlyThoseOfSd06() {
    Map<String, Integer> actual = new LinkedHashMap<>();
    for (IdentityErrorCode code : IdentityErrorCode.values()) {
      int status =
          switch (code.kind()) {
            case UNAUTHENTICATED -> 401;
            case FORBIDDEN -> 403;
            case NOT_FOUND -> 404;
            case CONFLICT -> 409;
            case VALIDATION_FAILED -> 400;
            case RATE_LIMITED -> 429;
          };
      actual.put(code.name(), status);
    }
    assertThat(actual).containsExactlyInAnyOrderEntriesOf(SD06);
  }

  @Test
  @WithMockUser
  void eachCodeIsAnsweredWithItsStatusAndOnlyAGenericMessage() throws Exception {
    for (IdentityErrorCode code : IdentityErrorCode.values()) {
      MockHttpServletResponse response =
          mvc.perform(get("/api/test/throw/" + code.name())).andReturn().getResponse();
      assertThat(response.getStatus()).as(code.name()).isEqualTo(SD06.get(code.name()));
      String body = response.getContentAsString();
      assertThat(body)
          .as(code.name())
          .contains("\"success\":false")
          .contains("\"data\":null")
          .contains("\"code\":\"" + code.name() + "\"")
          .doesNotContain("Exception")
          .doesNotContain("at vn.");
    }
  }

  @Test
  @WithMockUser
  void rateLimitingTellsTheClientWhenToRetry() throws Exception {
    MockHttpServletResponse response =
        mvc.perform(get("/api/test/throw/RATE_LIMITED")).andReturn().getResponse();
    assertThat(response.getStatus()).isEqualTo(429);
    assertThat(response.getHeader("Retry-After")).isEqualTo("42");
  }
}
