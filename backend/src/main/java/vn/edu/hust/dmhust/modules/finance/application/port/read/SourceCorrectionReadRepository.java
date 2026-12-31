package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.SourceCorrection;

/** Finance-only origin metadata; private evidence content is not returned. */
public interface SourceCorrectionReadRepository {
  Optional<SourceCorrection> find(UUID id);

  Optional<SourceCorrection> origin(
      String sourceKind, UUID sourceId, String previous, String corrected);

  /** The origin with the highest sequence of a source whose revisions read {@code n:digest}. */
  Optional<SourceCorrection> latest(String sourceKind, UUID sourceId);
}
