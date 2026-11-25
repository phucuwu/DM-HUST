package vn.edu.hust.dmhust.modules.student.domain.repository.read;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.domain.RequestRow;

/** Persistence operations used by student read use cases. */
public interface CorrectionRequestReadRepository {

  Optional<RequestRow> find(UUID id);

  List<RequestRow> ofStudent(UUID accountId, int page, int size);

  long countOfStudent(UUID accountId);

  List<RequestRow> open(int page, int size);

  long countOpen();
}
