package vn.edu.hust.dmhust.platform.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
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
}
