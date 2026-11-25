package vn.edu.hust.dmhust.modules.student.application.port.read;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.domain.StudentSearchCriteria;

/** Read-only query port used by student directory read use cases. */
public interface StudentDirectoryReadRepository {

  Optional<DirectoryRow> find(UUID accountId);

  List<DirectoryRow> search(StudentSearchCriteria criteria, Set<ProfileStatus> states);

  long count(StudentSearchCriteria criteria, Set<ProfileStatus> states);
}
