package vn.edu.hust.archfixture.modules.alpha.infrastructure.persistence;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.util.UUID;

/** A persistence entity, which must never appear in a web signature. */
@Entity
public class AlphaEntity {
  @Id private UUID id;
}
