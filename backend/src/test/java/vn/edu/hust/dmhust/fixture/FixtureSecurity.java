package vn.edu.hust.dmhust.fixture;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Test-only authenticated principal for MockMvc requests. It exists only in test sources; the
 * packaged service has no way to authenticate until S1-F02.
 */
public final class FixtureSecurity {

  private FixtureSecurity() {}

  public static RequestPostProcessor testUser() {
    return user("fixture-user").roles("FIXTURE");
  }
}
