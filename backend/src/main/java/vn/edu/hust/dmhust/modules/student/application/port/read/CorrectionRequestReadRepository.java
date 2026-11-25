package vn.edu.hust.dmhust.modules.student.application.port.read;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Read-only query port used by correction request read use cases. */
public interface CorrectionRequestReadRepository {

  Optional<RequestRow> find(UUID id);

  List<RequestRow> ofStudent(UUID accountId, int page, int size);

  long countOfStudent(UUID accountId);

  List<RequestRow> open(int page, int size);

  long countOpen();
}
