package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;

/** Finance-owned snapshot; caller enforces its operation and scope permissions. */
public interface MeterReadRepository {
  Optional<Meter> find(UUID id);

  record Page(List<Meter> meters, long total, int page, int size) {
    public Page {
      meters = List.copyOf(meters);
    }
  }

  Page list(int page, int size);

  Page list(int page, int size, Optional<Meter.Utility> utility, boolean descending);
}
