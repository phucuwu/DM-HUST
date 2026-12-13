package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import vn.edu.hust.dmhust.modules.finance.domain.SourceCorrection;

/** Insert only after authorized caller validates actual source revisions, evidence and guards. */
public interface SourceCorrectionWriteRepository {
  void insert(SourceCorrection correction);
}
