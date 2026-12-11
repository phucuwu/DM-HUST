package vn.edu.hust.dmhust.platform.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;
import vn.edu.hust.dmhust.platform.security.PlatformSecurityConfig;

@WebMvcTest(controllers = GlobalExceptionHandlerTest.ProbeController.class)
@Import({
  PlatformSecurityConfig.class,
  GlobalExceptionHandler.class,
  GlobalExceptionHandlerTest.ProbeController.class
})
class GlobalExceptionHandlerTest {

  @Autowired MockMvc mvc;

  record SampleBody(String name) {}

  @RestController
  static class ProbeController {
    @GetMapping("/api/probe/unauthenticated")
    void unauthenticated() {
      throw DomainException.unauthenticated(
          "AUTH_INVALID_CREDENTIALS", "The email or password is incorrect.");
    }

    @GetMapping("/api/probe/forbidden")
    void forbidden() {
      throw DomainException.forbidden("ACCOUNT_NOT_ELIGIBLE", "This account cannot sign in.");
    }

    @GetMapping("/api/probe/not-found")
    void notFound() {
      throw DomainException.notFound();
    }

    @GetMapping("/api/probe/conflict")
    void conflict() {
      throw DomainException.conflict("EMAIL_ALREADY_USED", "This email is already used.");
    }

    @GetMapping("/api/probe/validation")
    void validation() {
      throw DomainException.validation(
          List.of(new ValidationError("email", "INVALID_FORMAT", "Must be an email address.")));
    }

    @GetMapping("/api/probe/rate-limited")
    void rateLimited() {
      throw DomainException.rateLimited(
          "RATE_LIMITED", "Too many requests. Try again later.", Duration.ofSeconds(42));
    }

    @GetMapping("/api/probe/lock-timeout")
    void lockTimeout() {
      throw new org.springframework.dao.CannotAcquireLockException("lock_timeout (55P03)");
    }

    @GetMapping("/api/probe/deadlock")
    void deadlock() {
      throw new org.springframework.dao.PessimisticLockingFailureException("deadlock (40P01)");
    }

    @PostMapping("/api/probe/body")
    void body(@RequestBody SampleBody body) {}
  }

  @Test
  @WithMockUser
  void mapsAllDomainExceptionKindsToExpectedStatusAndEnvelope() throws Exception {
    mvc.perform(get("/api/probe/unauthenticated"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("AUTH_INVALID_CREDENTIALS"));

    mvc.perform(get("/api/probe/forbidden"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error.code").value("ACCOUNT_NOT_ELIGIBLE"));

    mvc.perform(get("/api/probe/not-found"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));

    mvc.perform(get("/api/probe/conflict"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("EMAIL_ALREADY_USED"));

    mvc.perform(get("/api/probe/validation"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.error.details[0].field").value("email"))
        .andExpect(jsonPath("$.error.details[0].code").value("INVALID_FORMAT"));

    mvc.perform(get("/api/probe/rate-limited"))
        .andExpect(status().isTooManyRequests())
        .andExpect(header().string("Retry-After", "42"))
        .andExpect(jsonPath("$.error.code").value("RATE_LIMITED"));
  }

  @Test
  @WithMockUser
  void lockContentionMapsToTheSingleRetryCode() throws Exception {
    for (String path : List.of("/api/probe/lock-timeout", "/api/probe/deadlock")) {
      mvc.perform(get(path))
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.success").value(false))
          .andExpect(jsonPath("$.error.code").value("CONCURRENT_RETRY"));
    }
  }

  @Test
  @WithMockUser
  void unknownJsonPropertyReturnsUnknownField() throws Exception {
    mvc.perform(
            post("/api/probe/body")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"ok\",\"extra\":1}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.error.details[0].field").value("extra"))
        .andExpect(jsonPath("$.error.details[0].code").value("UNKNOWN_FIELD"));
  }
}
