package vn.edu.hust.schemafixture;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * Test-only entity mapped to a table that no changeset creates. It lives outside the application's
 * scanned packages and is added only by {@code SchemaValidationIT}.
 */
@Entity
@Table(name = "schema_fixture_missing")
public class MissingTableEntity {

  @Id private UUID id;
}
