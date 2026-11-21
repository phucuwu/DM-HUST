package vn.edu.hust.archfixture.softdelete;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.util.UUID;
import vn.edu.hust.dmhust.platform.persistence.softdelete.SoftDeletableEntity;

/** VIOLATION (AC-S1-F01-004-03): soft-deletable, but without the softDelete filter. */
@Entity
public class UnfilteredItem extends SoftDeletableEntity {
  @Id private UUID id;
}
