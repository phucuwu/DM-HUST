package vn.edu.hust.archfixture.softdelete;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** VIOLATION (AC-S1-F01-004-03): a soft-deletable entity's repository with every hard delete. */
public interface HardDeleteRepository extends JpaRepository<FilteredItem, UUID> {}
