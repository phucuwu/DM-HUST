package vn.edu.hust.archfixture.modules.naming.infrastructure.persistence.jpa;

import org.springframework.data.repository.Repository;
import org.springframework.data.repository.RepositoryDefinition;

class JpaRepositoryFixtures {
  interface ItemJpaRepository extends Repository<String, Long> {}

  @RepositoryDefinition(domainClass = String.class, idClass = Long.class)
  interface ItemStore {}
}
