package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import vn.edu.hust.dmhust.modules.finance.domain.Meter;

/** Meter insert participates in the caller's authorized read-write transaction. */
public interface MeterWriteRepository {
  void insert(Meter meter);
}
