package vn.edu.hust.fixtures;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Test-only repository for {@link FixtureItem}. */
public interface FixtureItemRepository extends JpaRepository<FixtureItem, UUID> {

  boolean existsByName(String name);
}
