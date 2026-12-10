package vn.edu.hust.dmhust.modules.application.infrastructure.persistence.adapter;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.application.application.port.read.IntakeReadRepository;
import vn.edu.hust.dmhust.modules.application.application.port.read.IntakeRow;
import vn.edu.hust.dmhust.modules.application.application.port.read.ReadSlice;
import vn.edu.hust.dmhust.modules.application.infrastructure.persistence.entity.IntakeEntity;

/** Intake reads through JPA, so the {@code jsonb} document rules map as on write. */
@Repository
public class IntakeReadRepositoryAdapter implements IntakeReadRepository {

  @PersistenceContext private EntityManager entityManager;

  @Override
  public ReadSlice<IntakeRow> intakes(Boolean published, long offset, int size) {
    String where =
        published == null
            ? ""
            : published ? " where i.publishedAt is not null" : " where i.publishedAt is null";
    return slice(where, " order by i.createdAt desc, i.id desc", offset, size);
  }

  @Override
  public Optional<IntakeRow> intake(UUID id) {
    return Optional.ofNullable(entityManager.find(IntakeEntity.class, id))
        .map(IntakeReadRepositoryAdapter::row);
  }

  // TRACE: US-S2-F13-001 AC-S2-F13-001-04
  @Override
  public ReadSlice<IntakeRow> publishedIntakes(long offset, int size) {
    return slice(
        " where i.publishedAt is not null and i.cancelledAt is null",
        " order by i.opensAt desc, i.id desc",
        offset,
        size);
  }

  private ReadSlice<IntakeRow> slice(String where, String order, long offset, int size) {
    long total =
        entityManager
            .createQuery("select count(i) from IntakeEntity i" + where, Long.class)
            .getSingleResult();
    var items =
        entityManager
            .createQuery("select i from IntakeEntity i" + where + order, IntakeEntity.class)
            .setFirstResult(Math.toIntExact(offset))
            .setMaxResults(size)
            .getResultStream()
            .map(IntakeReadRepositoryAdapter::row)
            .toList();
    return new ReadSlice<>(items, total);
  }

  private static IntakeRow row(IntakeEntity e) {
    return new IntakeRow(
        e.getId(),
        e.getName(),
        e.getOpensAt(),
        e.getClosesAt(),
        e.getStayStart(),
        e.getStayEnd(),
        e.getReviewDeadline(),
        e.getAllocationClosesAt(),
        e.getEligibilityText(),
        e.getDocumentRules(),
        e.getRankingPolicy(),
        e.getPublishedAt(),
        e.getCancelledAt(),
        e.getVersion());
  }
}
