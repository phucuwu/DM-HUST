package vn.edu.hust.dmhust.platform.persistence.softdelete;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

/**
 * The only base repository of a soft-deletable entity (DEC §4.8). It exposes find and save methods
 * and no {@code delete*}, so a hard delete is impossible through a repository. Every find skips
 * deleted rows (the platform filter); use {@link SoftDeleteBypass} to read them.
 */
// TRACE: US-S1-F01-004 AC-S1-F01-004-01 AC-S1-F01-004-03
@NoRepositoryBean
public interface SoftDeleteRepository<T extends SoftDeletableEntity, ID> extends Repository<T, ID> {

  Optional<T> findById(ID id);

  boolean existsById(ID id);

  List<T> findAll();

  List<T> findAll(Sort sort);

  Page<T> findAll(Pageable pageable);

  long count();

  <S extends T> S save(S entity);
}
