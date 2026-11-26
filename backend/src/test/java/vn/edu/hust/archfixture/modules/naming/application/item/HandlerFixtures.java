package vn.edu.hust.archfixture.modules.naming.application.item;

import vn.edu.hust.archfixture.modules.naming.application.port.read.ReadRepositoryFixtures.ItemReadRepository;
import vn.edu.hust.archfixture.modules.naming.domain.repository.write.WriteRepositoryFixtures.ItemWriteRepository;

class HandlerFixtures {
  static class ManageItemHandler {
    ManageItemHandler(ItemWriteRepository repository) {}
  }

  static class ReadItemHandler {
    ReadItemHandler(ItemReadRepository repository) {}
  }

  static class ReadUnsafeHandler {
    ReadUnsafeHandler(ItemWriteRepository repository) {}
  }

  static class FindItemHandler {}
}
