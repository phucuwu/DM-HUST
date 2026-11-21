package vn.edu.hust.fixtures;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Filter;
import vn.edu.hust.dmhust.platform.persistence.softdelete.SoftDeletableEntity;

/** Test-only soft-deletable entity (table {@code archive_item} in test-fixtures.xml). */
@Entity
@Table(name = "archive_item")
@Filter(name = SoftDeletableEntity.FILTER)
public class ArchiveItem extends SoftDeletableEntity {

  @Id private UUID id;

  private String name;

  protected ArchiveItem() {}

  public ArchiveItem(UUID id, String name) {
    this.id = id;
    this.name = name;
  }

  public UUID getId() {
    return id;
  }

  public String getName() {
    return name;
  }
}
