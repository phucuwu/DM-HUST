package vn.edu.hust.fixtures;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import vn.edu.hust.dmhust.platform.persistence.softdelete.SoftDeleteRepository;

/** Test-only repository: find and save only, as the platform base allows. */
public interface ArchiveItemRepository extends SoftDeleteRepository<ArchiveItem, UUID> {

  /** A Spring Data derived query. */
  List<ArchiveItem> findByName(String name);

  /** A JPQL query. */
  @Query("select a from ArchiveItem a where a.name like :prefix%")
  List<ArchiveItem> listByPrefix(String prefix);
}
