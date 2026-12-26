package vn.edu.hust.dmhust.modules.accommodation.domain.repository.write;

import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent;

/** Appends residency events in the caller's transaction. Rows are never changed or deleted. */
public interface ResidencyEventWriteRepository {
  void create(ResidencyEvent event);
}
