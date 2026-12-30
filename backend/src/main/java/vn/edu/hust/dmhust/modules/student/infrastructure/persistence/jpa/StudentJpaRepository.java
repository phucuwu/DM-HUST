package vn.edu.hust.dmhust.modules.student.infrastructure.persistence.jpa;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;
import vn.edu.hust.dmhust.modules.student.application.port.read.HomeProfileRow;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.entity.StudentEntity;

/** Spring Data repository for {@link StudentEntity}; declares no delete methods. */
public interface StudentJpaRepository extends Repository<StudentEntity, UUID> {

  Optional<StudentEntity> findByAccountId(UUID accountId);

  Optional<HomeProfileRow> findHomeProfileByAccountId(UUID accountId);
}
