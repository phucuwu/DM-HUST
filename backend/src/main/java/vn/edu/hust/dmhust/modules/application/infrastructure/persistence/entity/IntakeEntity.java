package vn.edu.hust.dmhust.modules.application.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import vn.edu.hust.dmhust.modules.application.domain.Intake;
import vn.edu.hust.dmhust.modules.application.domain.IntakeDraft;

/** A row of {@code intake} (changesets application-001, 007 and 008). */
@Entity
@Table(name = "intake")
public class IntakeEntity {

  @Id private UUID id;

  @Column(name = "name", nullable = false, length = 200)
  private String name;

  @Column(name = "opens_at")
  private Instant opensAt;

  @Column(name = "closes_at")
  private Instant closesAt;

  @Column(name = "stay_start")
  private LocalDate stayStart;

  @Column(name = "stay_end")
  private LocalDate stayEnd;

  @Column(name = "review_deadline")
  private Instant reviewDeadline;

  @Column(name = "allocation_closes_at")
  private Instant allocationClosesAt;

  @Column(name = "eligibility_text", length = 2000)
  private String eligibilityText;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "document_rules", columnDefinition = "jsonb")
  private Map<String, List<String>> documentRules;

  @Column(name = "ranking_policy", nullable = false, length = 20)
  private String rankingPolicy;

  @Column(name = "published_at")
  private Instant publishedAt;

  @Column(name = "published_by")
  private UUID publishedBy;

  @Column(name = "cancelled_at")
  private Instant cancelledAt;

  @Column(name = "cancelled_by")
  private UUID cancelledBy;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "created_by", nullable = false, updatable = false)
  private UUID createdBy;

  /** Null until first persisted, so a save of a new row is an insert. */
  @Version
  @Column(name = "version", nullable = false)
  private Long version;

  protected IntakeEntity() {}

  public static IntakeEntity created(Intake intake, UUID actor, Instant now) {
    IntakeEntity entity = new IntakeEntity();
    entity.id = intake.id();
    entity.createdAt = now;
    entity.createdBy = actor;
    entity.apply(intake);
    return entity;
  }

  /** Copies every changeable field; the id and creation stamps never change. */
  public void apply(Intake intake) {
    IntakeDraft draft = intake.draft();
    name = draft.name();
    opensAt = draft.opensAt();
    closesAt = draft.closesAt();
    stayStart = draft.stayStart();
    stayEnd = draft.stayEnd();
    reviewDeadline = draft.reviewDeadline();
    allocationClosesAt = draft.allocationClosesAt();
    eligibilityText = draft.eligibilityText();
    documentRules = new LinkedHashMap<>(draft.documentRules());
    rankingPolicy = intake.rankingPolicy();
    publishedAt = intake.publishedAt();
    publishedBy = intake.publishedBy();
    cancelledAt = intake.cancelledAt();
    cancelledBy = intake.cancelledBy();
  }

  public Intake toDomain() {
    return Intake.restore(
        id,
        new IntakeDraft(
            name,
            opensAt,
            closesAt,
            stayStart,
            stayEnd,
            reviewDeadline,
            allocationClosesAt,
            eligibilityText,
            getDocumentRules()),
        rankingPolicy,
        publishedAt,
        publishedBy,
        cancelledAt,
        cancelledBy);
  }

  public UUID getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public Instant getOpensAt() {
    return opensAt;
  }

  public Instant getClosesAt() {
    return closesAt;
  }

  public LocalDate getStayStart() {
    return stayStart;
  }

  public LocalDate getStayEnd() {
    return stayEnd;
  }

  public Instant getReviewDeadline() {
    return reviewDeadline;
  }

  public Instant getCancelledAt() {
    return cancelledAt;
  }

  public UUID getCancelledBy() {
    return cancelledBy;
  }

  public Instant getAllocationClosesAt() {
    return allocationClosesAt;
  }

  public String getEligibilityText() {
    return eligibilityText;
  }

  public Map<String, List<String>> getDocumentRules() {
    return documentRules == null ? Map.of() : Map.copyOf(documentRules);
  }

  public String getRankingPolicy() {
    return rankingPolicy;
  }

  public Instant getPublishedAt() {
    return publishedAt;
  }

  public UUID getPublishedBy() {
    return publishedBy;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public UUID getCreatedBy() {
    return createdBy;
  }

  public Long getVersion() {
    return version;
  }
}
