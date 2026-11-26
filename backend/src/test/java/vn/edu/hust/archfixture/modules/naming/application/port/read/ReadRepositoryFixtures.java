package vn.edu.hust.archfixture.modules.naming.application.port.read;

import java.util.List;
import java.util.Optional;

public class ReadRepositoryFixtures {
  public record ItemRow(String name) {}

  public interface ItemReadRepository {
    List<ItemRow> list();
  }

  public interface ItemLookup {
    Optional<ItemRow> find();
  }

  interface ItemCount {
    long count();
  }
}
