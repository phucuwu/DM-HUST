package vn.edu.hust.archfixture.modules.alpha.domain.repository.write;

import vn.edu.hust.archfixture.modules.alpha.domain.PureDomain;

/** Allowed: write repository contract depending only on domain types. */
public interface ValidWriteRepository {
  void save(PureDomain domain);
}
