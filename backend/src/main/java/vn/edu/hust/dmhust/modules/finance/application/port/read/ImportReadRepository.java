package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingImport;

/** Finance-owned source/report snapshot. Caller enforces operation and resource authorization. */
public interface ImportReadRepository {
  Optional<ReadingImport> find(UUID id);
}
