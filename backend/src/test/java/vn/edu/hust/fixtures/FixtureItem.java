package vn.edu.hust.fixtures;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.UUID;

/** Test-only entity backing the HTTP convention fixtures (table in test-fixtures.xml). */
@Entity
@Table(name = "fixture_item")
public class FixtureItem {

  @Id private UUID id;

  private String name;

  @Version private long version;

  protected FixtureItem() {}

  public FixtureItem(UUID id, String name) {
    this.id = id;
    this.name = name;
  }

  public UUID getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public void rename(String newName) {
    this.name = newName;
  }
}
