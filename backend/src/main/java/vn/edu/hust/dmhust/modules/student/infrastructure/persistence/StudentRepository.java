package vn.edu.hust.dmhust.modules.student.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Student profiles, keyed by account id. */
public interface StudentRepository extends JpaRepository<StudentEntity, UUID> {}
