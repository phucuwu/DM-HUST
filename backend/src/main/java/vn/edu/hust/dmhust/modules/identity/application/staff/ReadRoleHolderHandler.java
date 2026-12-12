package vn.edu.hust.dmhust.modules.identity.application.staff;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.identity.application.port.read.StaffDirectoryQuery;
import vn.edu.hust.dmhust.modules.identity.application.port.read.StaffDirectoryReadRepository;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.identity.contract.RoleHolders;
import vn.edu.hust.dmhust.modules.identity.domain.NameFolding;

/**
 * The holders of a staff role for other modules (S2-F12 slice S7, contract {@link RoleHolders}).
 * The caller checks its own permission; this answers name, email and status only.
 */
@Service
@Transactional(readOnly = true)
public class ReadRoleHolderHandler implements RoleHolders {

  private final StaffDirectoryReadRepository directory;

  public ReadRoleHolderHandler(StaffDirectoryReadRepository directory) {
    this.directory = directory;
  }

  // TRACE: US-S2-F12-008 AC-S2-F12-008-03
  @Override
  public boolean holds(UUID accountId, RoleCode role) {
    Objects.requireNonNull(accountId, "accountId");
    return directory.holdsRole(accountId, role.name());
  }

  // TRACE: US-S2-F12-008 AC-S2-F12-008-01
  @Override
  public Page find(RoleCode role, Query query) {
    StaffDirectoryQuery filters =
        new StaffDirectoryQuery(
            fold(query.fullName()),
            fold(query.email()),
            Set.of(role.name()),
            query.active(),
            query.within(),
            query.page(),
            query.size(),
            query.descending());
    return new Page(
        directory.find(filters).stream()
            .map(row -> new Holder(row.id(), row.fullName(), row.email(), row.active()))
            .toList(),
        directory.count(filters));
  }

  private static String fold(String text) {
    return text == null || text.isBlank() ? null : NameFolding.fold(text.strip());
  }
}
