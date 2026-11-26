package vn.edu.hust.dmhust.modules.identity.api.port;

import jakarta.servlet.http.HttpServletRequest;

/** Rate-limits student self-registration attempts by client address. */
public interface RegistrationThrottle {

  /** Counts one registration attempt using the request's trusted source address. */
  void acquire(HttpServletRequest request);
}
