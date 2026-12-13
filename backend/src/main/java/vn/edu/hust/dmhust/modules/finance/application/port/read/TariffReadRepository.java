package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.time.YearMonth;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;

public interface TariffReadRepository {
  Optional<UtilityTariff.Rate> find(UUID tariffId);

  Optional<UtilityTariff.Rate> effective(UUID assignment, Meter.Utility utility, YearMonth month);
}
