package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.time.YearMonth;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;

public interface TariffReadRepository {
  record Query(UUID assignmentId, Meter.Utility utility, int page, int size, String sort) {
    public Query {
      if (page < 0
          || size < 1
          || size > 100
          || !Set.of("effectiveMonth,desc", "effectiveMonth,asc", "id,asc").contains(sort))
        throw new IllegalArgumentException("Invalid tariff page");
    }
  }

  record Entry(UUID id, UtilityTariff.Rate rate) {
    public Entry {
      Objects.requireNonNull(id);
      Objects.requireNonNull(rate);
    }
  }

  record Page(List<Entry> items, long total, int page, int size) {
    public Page {
      items = List.copyOf(items);
    }
  }

  Page page(Query query);

  Optional<UtilityTariff.Rate> find(UUID tariffId);

  Optional<UtilityTariff.Rate> effective(UUID assignment, Meter.Utility utility, YearMonth month);
}
