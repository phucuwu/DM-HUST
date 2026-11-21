package vn.edu.hust.archfixture.softdelete;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.util.UUID;
import org.hibernate.annotations.Filter;
import vn.edu.hust.dmhust.platform.persistence.softdelete.SoftDeletableEntity;

/** Allowed: soft-deletable with the filter. */
@Entity
@Filter(name = SoftDeletableEntity.FILTER)
public class FilteredItem extends SoftDeletableEntity {
  @Id private UUID id;
}
