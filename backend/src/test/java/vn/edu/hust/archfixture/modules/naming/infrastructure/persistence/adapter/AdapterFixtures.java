package vn.edu.hust.archfixture.modules.naming.infrastructure.persistence.adapter;

import vn.edu.hust.archfixture.modules.naming.application.port.read.ReadRepositoryFixtures.ItemReadRepository;
import vn.edu.hust.archfixture.modules.naming.domain.repository.write.WriteRepositoryFixtures.ItemWriteRepository;

class AdapterFixtures {
  static class ItemWriteRepositoryAdapter implements ItemWriteRepository {}

  abstract static class SyntheticItemReadRepositoryAdapter implements ItemReadRepository {}

  static class MisnamedAdapter implements ItemWriteRepository {}

  abstract static class MixedItemReadRepositoryAdapter extends SyntheticItemReadRepositoryAdapter
      implements ItemWriteRepository {}
}
