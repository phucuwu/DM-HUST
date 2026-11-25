package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;
import vn.edu.hust.dmhust.modules.identity.domain.repository.read.AccountReadRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.DuplicateAccountEmailException;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.UserAccountEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.write.UserAccountJpaRepository;

@Repository
public class AccountRepositoryAdapter implements AccountReadRepository, AccountWriteRepository {
  private final UserAccountJpaRepository jpa;

  public AccountRepositoryAdapter(UserAccountJpaRepository jpa) {
    this.jpa = jpa;
  }

  @Override
  public Optional<UserAccount> findById(UUID id) {
    return jpa.findById(id).map(UserAccountEntity::toDomain);
  }

  @Override
  public Optional<UserAccount> findByLoginEmail(String email) {
    return jpa.findByLoginEmail(email).map(UserAccountEntity::toDomain);
  }

  @Override
  public List<UserAccount> findAllById(Iterable<UUID> ids) {
    return jpa.findAllById(ids).stream().map(UserAccountEntity::toDomain).toList();
  }

  @Override
  public UserAccount saveAndFlush(UserAccount account) {
    return jpa.saveAndFlush(UserAccountEntity.fromDomain(account)).toDomain();
  }

  @Override
  public UserAccount register(UserAccount account) {
    try {
      return jpa.saveAndFlush(UserAccountEntity.fromDomain(account)).toDomain();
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
