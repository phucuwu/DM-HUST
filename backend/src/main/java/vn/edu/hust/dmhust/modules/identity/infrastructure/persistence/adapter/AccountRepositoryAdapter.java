package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.identity.domain.entity.UserAccountEntity;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.DuplicateAccountEmailException;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.write.UserAccountJpaRepository;

@Repository
public class AccountRepositoryAdapter implements AccountWriteRepository {
  private final UserAccountJpaRepository jpa;

  public AccountRepositoryAdapter(UserAccountJpaRepository jpa) {
    this.jpa = jpa;
  }

  @Override
  public Optional<UserAccountEntity> findById(UUID id) {
    return jpa.findById(id);
  }

  @Override
  public Optional<UserAccountEntity> findByLoginEmail(String email) {
    return jpa.findByLoginEmail(email);
  }

  @Override
  public List<UserAccountEntity> findAllById(Iterable<UUID> ids) {
    return jpa.findAllById(ids);
  }

  @Override
  public UserAccountEntity saveAndFlush(UserAccountEntity account) {
    return jpa.saveAndFlush(account);
  }

  @Override
  public UserAccountEntity register(UserAccountEntity account) {
    try {
      return jpa.saveAndFlush(account);
    } catch (DataIntegrityViolationException e) {
      for (Throwable t = e; t != null; t = t.getCause()) {
        if (t instanceof ConstraintViolationException v
            && "ux_user_account_login_email".equalsIgnoreCase(v.getConstraintName())) {
          throw new DuplicateAccountEmailException(e);
        }
      }
      throw e;
    }
  }
}
