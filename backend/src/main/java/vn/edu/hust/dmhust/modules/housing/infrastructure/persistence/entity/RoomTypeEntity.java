package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;
import vn.edu.hust.dmhust.modules.housing.domain.RoomType;

/** A row of {@code room_type} (changeset housing-002-room-type). Never deleted (BR-RT-27). */
@Entity
@Table(name = "room_type")
public class RoomTypeEntity {

  @Id private UUID id;

  @Column(name = "name", nullable = false, length = 200)
  private String name;

  @Column(name = "description", columnDefinition = "text")
  private String description;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 10)
  private RecordStatus status;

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
  private Long version;

  protected RoomTypeEntity() {}

  public static RoomTypeEntity created(RoomType type, UUID actor, Instant now) {
    RoomTypeEntity entity = new RoomTypeEntity();
    entity.id = type.id();
    entity.createdAt = now;
    entity.createdBy = actor;
    entity.apply(type, actor, now);
    return entity;
  }

  public RoomType toDomain() {
    return RoomType.of(id, name, description, status);
  }

  public void apply(RoomType type, UUID actor, Instant now) {
    name = type.name();
    description = type.description();
    status = type.status();
    updatedAt = now;
    updatedBy = actor;
  }

  public UUID getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public String getDescription() {
    return description;
  }

  public RecordStatus getStatus() {
    return status;
  }

  public long getVersion() {
    return version == null ? 0 : version;
  }
}
