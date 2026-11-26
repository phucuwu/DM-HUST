package vn.edu.hust.dmhust.modules.student.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import vn.edu.hust.dmhust.modules.student.domain.CorrectionRequestStatus;

/** JPA mapping for {@code profile_correction_request} (changeset student-003). */
@Entity
@Table(name = "profile_correction_request")
public class ProfileCorrectionRequestEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "account_id", nullable = false)
  private UUID accountId;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 20)
  private CorrectionRequestStatus status;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "requested_changes", nullable = false, columnDefinition = "jsonb")
  private Map<String, String> requestedChanges;

  @Column(name = "reason", nullable = false, columnDefinition = "text")
  private String reason;

  @Column(name = "submitted_at", nullable = false)
  private Instant submittedAt;

  @Column(name = "decided_at")
  private Instant decidedAt;

  @Column(name = "decided_by")
  private UUID decidedBy;

  @Column(name = "decision_reason", columnDefinition = "text")
  private String decisionReason;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "created_by", updatable = false)
  private UUID createdBy;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Column(name = "updated_by")
  private UUID updatedBy;

  @Version
  @Column(name = "version", nullable = false)
  private long version;

  protected ProfileCorrectionRequestEntity() {}

  public UUID getId() {
    return id;
  }

  public UUID getAccountId() {
    return accountId;
  }

  public CorrectionRequestStatus getStatus() {
    return status;
  }

  public Map<String, String> getRequestedChanges() {
    return requestedChanges == null
        ? Map.of()
        : Collections.unmodifiableMap(new LinkedHashMap<>(requestedChanges));
  }

  public String getReason() {
    return reason;
  }

  public Instant getSubmittedAt() {
    return submittedAt;
  }

  public Instant getDecidedAt() {
    return decidedAt;
  }

  public UUID getDecidedBy() {
    return decidedBy;
  }

  public String getDecisionReason() {
    return decisionReason;
  }

  public long getVersion() {
    return version;
  }
}
