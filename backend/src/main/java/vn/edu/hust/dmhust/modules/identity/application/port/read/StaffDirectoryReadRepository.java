package vn.edu.hust.dmhust.modules.identity.application.port.read;

import java.util.List;
import java.util.UUID;

/** The staff directory (S2-F12 slice S6): Staff accounts only, in a stable order. */
public interface StaffDirectoryReadRepository {

  /** One page, ordered by folded full name then id. */
  List<StaffDirectoryRow> find(StaffDirectoryQuery query);

  /** How many accounts match, for the page totals. */
  long count(StaffDirectoryQuery query);

  /** Whether the account holds the role (S2-F12 slice S7). */
  boolean holdsRole(UUID accountId, String role);
}
