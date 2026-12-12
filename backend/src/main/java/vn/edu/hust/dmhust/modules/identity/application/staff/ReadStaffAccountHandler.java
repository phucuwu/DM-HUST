package vn.edu.hust.dmhust.modules.identity.application.staff;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.application.port.read.StaffDirectoryQuery;
import vn.edu.hust.dmhust.modules.identity.application.port.read.StaffDirectoryReadRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;
import vn.edu.hust.dmhust.modules.identity.domain.NameFolding;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/** The staff directory for System Administrators (S2-F12 slice S6, US-S2-F12-007). */
@Service
@Transactional(readOnly = true)
public class ReadStaffAccountHandler {

  private final Permissions permissions;
  private final StaffDirectoryReadRepository directory;

  public ReadStaffAccountHandler(Permissions permissions, StaffDirectoryReadRepository directory) {
    this.permissions = permissions;
    this.directory = directory;
  }

  /**
   * Staff accounts matching every given filter, in a stable order (AC-S2-F12-007-01, 007-02).
   * Student accounts never appear.
   *
   * @throws vn.edu.hust.dmhust.platform.error.DomainException {@code FORBIDDEN} without the
   *     directory operation; {@code VALIDATION_FAILED} for an unknown role or status
   */
  // TRACE: US-S2-F12-007 AC-S2-F12-007-01 AC-S2-F12-007-02
  public StaffDirectoryPage directory(
      String fullName,
      String email,
      List<String> roles,
      List<String> statuses,
      int page,
      int size,
      boolean descending) {
    permissions.require(Operation.STAFF_DIRECTORY_READ);
    List<ValidationError> details = new ArrayList<>();
    Set<String> roleFilter = new HashSet<>();
    for (String role : roles == null ? List.<String>of() : roles) {
      try {
        RoleCode code = RoleCode.valueOf(role.strip());
        if (code.classification() != Classification.STAFF) {
          throw new IllegalArgumentException(role);
        }
        roleFilter.add(code.name());
      } catch (IllegalArgumentException e) {
        details.add(new ValidationError("role", "UNKNOWN_ROLE", "Is not a staff role."));
      }
    }
    Set<Boolean> activeFilter = new HashSet<>();
    for (String status : statuses == null ? List.<String>of() : statuses) {
      switch (status.strip().toUpperCase(Locale.ROOT)) {
        case "ACTIVE" -> activeFilter.add(true);
        case "INACTIVE" -> activeFilter.add(false);
        default ->
            details.add(new ValidationError("status", "UNKNOWN_STATUS", "Is ACTIVE or INACTIVE."));
      }
    }
    if (!details.isEmpty()) {
      throw IdentityErrorCode.validation(details);
    }
    StaffDirectoryQuery query =
        new StaffDirectoryQuery(
            fold(fullName), fold(email), roleFilter, activeFilter, null, page, size, descending);
    return new StaffDirectoryPage(directory.find(query), page, size, directory.count(query));
  }

  private static String fold(String text) {
    return text == null || text.isBlank() ? null : NameFolding.fold(text.strip());
  }
}
