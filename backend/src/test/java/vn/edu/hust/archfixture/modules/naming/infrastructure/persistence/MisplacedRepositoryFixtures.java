package vn.edu.hust.archfixture.modules.naming.infrastructure.persistence;

import org.springframework.data.repository.Repository;
import vn.edu.hust.archfixture.modules.naming.application.port.read.ReadRepositoryFixtures.ItemLookup;
import vn.edu.hust.archfixture.modules.naming.application.port.read.ReadRepositoryFixtures.ItemReadRepository;

class MisplacedRepositoryFixtures {
  interface MisplacedJpaRepository extends Repository<String, Long> {}

  abstract static class MisplacedItemReadRepositoryAdapter implements ItemReadRepository {}

  abstract static class MisplacedItemLookupAdapter implements ItemLookup {}
}
