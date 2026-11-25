package vn.edu.hust.archfixture.softdelete;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/**
 * VIOLATION (issue #15): manages a {@code SoftDeletableEntity} without extending {@code
 * SoftDeleteRepository}.
 */
public interface PlainRepositoryWithoutSoftDeleteBase extends Repository<FilteredItem, UUID> {
  Optional<FilteredItem> findById(UUID id);
}
