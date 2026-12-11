package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.util.Optional;
import java.util.UUID;

public interface IntakeReadRepository {

  /** Staff list, newest first; {@code published} null means every intake. */
  ReadSlice<IntakeRow> intakes(Boolean published, long offset, int size);

  Optional<IntakeRow> intake(UUID id);

  /** Published, not cancelled intakes, latest opening first (001-04). */
  ReadSlice<IntakeRow> publishedIntakes(long offset, int size);
}
