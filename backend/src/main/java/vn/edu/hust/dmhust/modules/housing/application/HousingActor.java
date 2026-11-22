package vn.edu.hust.dmhust.modules.housing.application;

import java.util.UUID;

/**
 * Who is calling a housing use case (research R2). Every housing mutation starts with {@link
 * #requireHousingManager()}: the check holds for any caller, not only HTTP.
 */
public interface HousingActor {

  /**
   * @return the caller's account id, for audit rows and the {@code *_by} columns
   * @throws org.springframework.security.access.AccessDeniedException unless the caller holds the
   *     HOUSING_MANAGER role; another role, such as System Administrator, gives no housing right
   */
  UUID requireHousingManager();
}
