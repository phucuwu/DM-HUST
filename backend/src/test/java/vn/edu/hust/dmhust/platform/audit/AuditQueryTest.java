package vn.edu.hust.dmhust.platform.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQuery;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import vn.edu.hust.dmhust.platform.web.PageQuery;

class AuditQueryTest {

  private final EntityManager entityManager = mock(EntityManager.class);
  private final AuditQuery query = new AuditQuery(entityManager);

  @Test
  void forTargetRejectsOutOfBoundsPageAndSize() {
    assertThatThrownBy(() -> query.forTarget("STUDENT_PROFILE", "id-1", Set.of("EV"), -1, 20))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> query.forTarget("STUDENT_PROFILE", "id-1", Set.of("EV"), 0, 0))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            query.forTarget("STUDENT_PROFILE", "id-1", Set.of("EV"), 0, PageQuery.MAX_SIZE + 1))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void searchSliceRejectsOutOfBoundsPageAndSize() {
    assertThatThrownBy(() -> query.searchSlice(AuditSearch.in(Set.of("FINANCE"), -1, 20)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> query.searchSlice(AuditSearch.in(Set.of("FINANCE"), 0, 0)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> query.searchSlice(AuditSearch.in(Set.of("FINANCE"), 0, PageQuery.MAX_SIZE + 1)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void correctionsForValidatesInputsAndShortCircuitsEmptyCollections() {
    assertThatThrownBy(() -> query.correctionsFor(Set.of("FINANCE"), List.of(UUID.randomUUID()), 0))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            query.correctionsFor(
                Set.of("FINANCE"), List.of(UUID.randomUUID()), PageQuery.MAX_SIZE + 1))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> query.correctionsFor(Set.of("UNKNOWN"), List.of(UUID.randomUUID()), 10))
        .isInstanceOf(IllegalArgumentException.class);

    assertThat(query.correctionsFor(Set.of(), List.of(UUID.randomUUID()), 10)).isEmpty();
    assertThat(query.correctionsFor(Set.of("FINANCE"), List.of(), 10)).isEmpty();
    verifyNoInteractions(entityManager);
  }

  @Test
  void existsValidatesDomainAndShortCircuitsEmptyEventTypes() {
    assertThatThrownBy(() -> query.exists(null, "INVOICE", "1", Set.of("EV")))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> query.exists("UNKNOWN", "INVOICE", "1", Set.of("EV")))
        .isInstanceOf(IllegalArgumentException.class);

    assertThat(query.exists("FINANCE", "INVOICE", "1", Set.of())).isFalse();
    verifyNoInteractions(entityManager);
  }

  @Test
  void usesPerDomainUnionOnlyForMultiDomainScansWithoutSingleRowIndexes() {
    Instant now = Instant.parse("2026-12-01T00:00:00Z");
    assertThat(AuditQuery.usesPerDomainUnion(AuditSearch.in(Set.of("FINANCE"), 0, 20))).isFalse();
    assertThat(
            AuditQuery.usesPerDomainUnion(
                AuditSearch.in(Set.of("APPLICATION", "RESIDENCY"), 0, 20)))
        .isTrue();
    assertThat(
            AuditQuery.usesPerDomainUnion(
                new AuditSearch(
                        Set.of("APPLICATION", "FINANCE", "RESIDENCY"),
                        "ASSIGNMENT",
                        null,
                        "ROOM_ALLOCATED",
                        null,
                        null,
                        now.minusSeconds(60),
                        now,
                        0,
                        20)
                    .olderThan(now.minusSeconds(10), UUID.randomUUID())))
        .isTrue();
    assertThat(
            AuditQuery.usesPerDomainUnion(
                new AuditSearch(
                    Set.of("APPLICATION", "RESIDENCY"),
                    null,
                    "REF-1",
                    null,
                    null,
                    null,
                    null,
                    null,
                    0,
                    20)))
        .isTrue();
    assertThat(
            AuditQuery.usesPerDomainUnion(
                new AuditSearch(
                    Set.of("APPLICATION", "RESIDENCY"),
                    "ASSIGNMENT",
                    "REF-1",
                    null,
                    null,
                    null,
                    null,
                    null,
                    0,
                    20)))
        .isFalse();
    assertThat(
            AuditQuery.usesPerDomainUnion(
                new AuditSearch(
                    Set.of("APPLICATION", "RESIDENCY"),
                    null,
                    null,
                    null,
                    UUID.randomUUID(),
                    null,
                    null,
                    null,
                    0,
                    20)))
        .isFalse();
    assertThat(
            AuditQuery.usesPerDomainUnion(
                new AuditSearch(
                    Set.of("APPLICATION", "RESIDENCY"),
                    null,
                    null,
                    null,
                    null,
                    UUID.randomUUID(),
                    null,
                    null,
                    0,
                    20)))
        .isFalse();
  }

  @Test
  void searchSliceDispatchesPerDomainUnionWithOffsetAndBranchLimit() {
    Query nativeQuery = mock(Query.class);
    when(nativeQuery.setParameter(anyString(), any())).thenReturn(nativeQuery);
    when(nativeQuery.getResultList()).thenReturn(List.of());
    when(entityManager.createNativeQuery(anyString(), eq(AuditEventEntity.class)))
        .thenReturn(nativeQuery);

    query.searchSlice(AuditSearch.in(Set.of("RESIDENCY", "APPLICATION"), 2, 10));

    ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
    verify(entityManager).createNativeQuery(sqlCaptor.capture(), eq(AuditEventEntity.class));
    assertThat(sqlCaptor.getValue())
        .contains("UNION ALL")
        .contains("LIMIT :branchLimit")
        .contains("OFFSET :offset LIMIT :limit");
    verify(nativeQuery).setParameter("domain0", "APPLICATION");
    verify(nativeQuery).setParameter("domain1", "RESIDENCY");
    verify(nativeQuery).setParameter("branchLimit", 31L);
    verify(nativeQuery).setParameter("offset", 20L);
    verify(nativeQuery).setParameter("limit", 11);
  }

  @Test
  @SuppressWarnings("unchecked")
  void searchSliceFallsBackToJpqlForSingleDomainAndSelectiveIndexes() {
    TypedQuery<AuditEventEntity> jpqlQuery = mock(TypedQuery.class);
    when(jpqlQuery.setParameter(anyString(), any())).thenReturn(jpqlQuery);
    when(jpqlQuery.setFirstResult(any(Integer.class))).thenReturn(jpqlQuery);
    when(jpqlQuery.setMaxResults(any(Integer.class))).thenReturn(jpqlQuery);
    when(jpqlQuery.getResultList()).thenReturn(List.of());
    when(entityManager.createQuery(anyString(), eq(AuditEventEntity.class))).thenReturn(jpqlQuery);

    query.searchSlice(AuditSearch.in(Set.of("FINANCE"), 0, 10));
    query.searchSlice(
        new AuditSearch(
            Set.of("APPLICATION", "RESIDENCY"),
            "ASSIGNMENT",
            "REF-1",
            null,
            null,
            null,
            null,
            null,
            0,
            10));

    verify(entityManager, org.mockito.Mockito.never())
        .createNativeQuery(anyString(), eq(AuditEventEntity.class));
  }
}
