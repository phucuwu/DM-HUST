package vn.edu.hust.dmhust.modules.accommodation.infrastructure.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StaffOperation;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StudentSelfService;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Refuses a {@link StudentSelfService} endpoint before Spring MVC reads its body: anonymous → 401
 * {@code AUTH_REQUIRED}; not classified Student → 403 {@code FORBIDDEN}. The student module's own
 * check is internal to it, so accommodation has this one (research R-13). A {@link StaffOperation}
 * endpoint is refused at the same point unless the caller's roles allow its operation.
 */
@Component
class AccommodationAuthorizationInterceptor implements HandlerInterceptor {

  private final IdentityQueries identity;
  private final Permissions permissions;

  AccommodationAuthorizationInterceptor(
      @Lazy IdentityQueries identity, @Lazy Permissions permissions) {
    this.identity = identity;
    this.permissions = permissions;
  }

  @Override
  public boolean preHandle(
      HttpServletRequest request, HttpServletResponse response, Object handler) {
    if (!(handler instanceof HandlerMethod method)) {
      return true;
    }
    StaffOperation staff = method.getMethodAnnotation(StaffOperation.class);
    if (staff != null) {
      permissions.require(staff.value());
      return true;
    }
    if (!selfService(method)) {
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
