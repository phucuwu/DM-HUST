package vn.edu.hust.archfixture.softdelete;

import java.util.UUID;
import vn.edu.hust.dmhust.platform.persistence.softdelete.SoftDeleteRepository;

/** VIOLATION (AC-S1-F01-004-03): the right base, plus a hand-written hard delete. */
public interface DeclaresDeleteRepository extends SoftDeleteRepository<FilteredItem, UUID> {
  void deleteByIdIn(Iterable<UUID> ids);
}
