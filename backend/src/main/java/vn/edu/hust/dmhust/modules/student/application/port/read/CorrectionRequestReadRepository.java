package vn.edu.hust.dmhust.modules.student.application.port.read;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Read-only query port used by correction request read use cases. */
public interface CorrectionRequestReadRepository {

  Optional<CorrectionRequestRow> find(UUID id);

  List<CorrectionRequestRow> ofStudent(UUID accountId, int page, int size);

  long countOfStudent(UUID accountId);

  List<CorrectionRequestRow> open(int page, int size);

  long countOpen();
}
