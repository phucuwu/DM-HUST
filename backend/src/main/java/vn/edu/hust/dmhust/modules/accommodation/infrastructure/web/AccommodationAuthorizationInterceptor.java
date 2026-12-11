package vn.edu.hust.dmhust.modules.accommodation.infrastructure.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StudentSelfService;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Refuses a {@link StudentSelfService} endpoint before Spring MVC reads its body: anonymous → 401
 * {@code AUTH_REQUIRED}; not classified Student → 403 {@code FORBIDDEN}. The student module's own
 * check is internal to it, so accommodation has this one (research R-13).
 */
@Component
class AccommodationAuthorizationInterceptor implements HandlerInterceptor {

  private final IdentityQueries identity;

  AccommodationAuthorizationInterceptor(@Lazy IdentityQueries identity) {
    this.identity = identity;
  }

  @Override
  public boolean preHandle(
      HttpServletRequest request, HttpServletResponse response, Object handler) {
    if (!(handler instanceof HandlerMethod method) || !selfService(method)) {
      return true;
    }
    CurrentAccount account =
        identity
            .current()
            .orElseThrow(() ->
                DomainException.unauthenticated("AUTH_REQUIRED", "Authentication is required."));
    if (!account.isStudent()) {
      throw DomainException.forbidden(
          "FORBIDDEN", "Only a Student account may access this resource.");
    }
    return true;
  }

  private static boolean selfService(HandlerMethod method) {
    return AnnotatedElementUtils.hasAnnotation(method.getMethod(), StudentSelfService.class)
        || AnnotatedElementUtils.hasAnnotation(method.getBeanType(), StudentSelfService.class);
  }
}
