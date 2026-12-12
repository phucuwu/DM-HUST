package vn.edu.hust.dmhust.modules.identity.contract;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Who holds a staff role, for other modules (S2-F12 slice S7). Housing uses it for the
 * Accommodation Staff selector (AC-S2-F12-008-01) and to check a building-change target
 * (AC-S2-F12-008-03). It exposes name, sign-in email and status only: never credentials or the
 * other roles.
 */
public interface RoleHolders {

  /** One account holding the role. */
  record Holder(UUID accountId, String fullName, String email, boolean active) {}

  /**
   * Filters: a partial full name (accents and case ignored), a partial email (case ignored), any of
   * the statuses ({@code true} for Active; empty for any), and, when {@code within} is not {@code
   * null}, only those account ids. Pages count from 0, ordered by name then id; {@code descending}
   * reverses both.
   */
  record Query(
      String fullName,
      String email,
      Set<Boolean> active,
      Set<UUID> within,
      int page,
      int size,
      boolean descending) {

    public Query {
      active = active == null ? Set.of() : Set.copyOf(active);
      within = within == null ? null : Set.copyOf(within);
    }
  }

  /** One page of holders, ordered by name then id, and how many match in all. */
  record Page(List<Holder> items, long total) {

    public Page {
      items = List.copyOf(items);
    }
  }

  /**
   * Whether the account holds {@code role} now. Joins the caller's transaction; a caller that holds
   * the account's {@code user_account} row lock ({@link AccountStatusQuery#lockForShare}) gets an
   * answer no role change can overtake before it commits.
   */
  boolean holds(UUID accountId, RoleCode role);

  /** The Staff accounts holding {@code role} that match {@code query}. */
  Page find(RoleCode role, Query query);
}
