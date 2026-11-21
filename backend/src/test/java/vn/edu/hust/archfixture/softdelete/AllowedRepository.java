package vn.edu.hust.archfixture.softdelete;

import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.platform.persistence.softdelete.SoftDeleteRepository;

/** Allowed: the platform base with an extra find method. */
public interface AllowedRepository extends SoftDeleteRepository<FilteredItem, UUID> {
  List<FilteredItem> findAllByDeletedAtIsNotNull();
}
