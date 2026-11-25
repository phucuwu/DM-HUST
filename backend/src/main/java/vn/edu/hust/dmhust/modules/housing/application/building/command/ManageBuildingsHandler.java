package vn.edu.hust.dmhust.modules.housing.application.building.command;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.housing.application.HousingActor;
import vn.edu.hust.dmhust.modules.housing.application.HousingVersions;
import vn.edu.hust.dmhust.modules.housing.application.HousingViews.BuildingView;
import vn.edu.hust.dmhust.modules.housing.application.Outcome;
import vn.edu.hust.dmhust.modules.housing.domain.Building;
import vn.edu.hust.dmhust.modules.housing.domain.Changes;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.modules.housing.domain.HousingRuleException;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;
import vn.edu.hust.dmhust.modules.housing.domain.repository.read.HousingReadRepository;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.BuildingWriteRepository;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.HousingWrite;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;

/**
 * Building operations (US-S1-F04-001; DEC Q-08, BQ-06, BQ-12, BQ-13, BQ-18). Only a Housing Manager
 * may call them. Edit, deactivation, reactivation and deletion lock the building {@code FOR UPDATE}
 * and check after the lock (data-model.md §5); room creation holds it {@code FOR SHARE}, so the two
 * never interleave (AC-S1-F04-001-06).
 */
@Service
public class ManageBuildingsHandler {

  static final String TARGET = "BUILDING";

  private final HousingActor actor;
  private final BuildingWriteRepository buildings;
  private final HousingReadRepository queries;
  private final HousingWrite write;
  private final AuditRecorder audit;
  private final Clock clock;

  public ManageBuildingsHandler(
      HousingActor actor,
      BuildingWriteRepository buildings,
      HousingReadRepository queries,
      HousingWrite write,
      AuditRecorder audit,
      Clock clock) {
    this.actor = actor;
    this.buildings = buildings;
    this.queries = queries;
    this.write = write;
    this.audit = audit;
    this.clock = clock;
  }

  // TRACE: US-S1-F04-001 AC-S1-F04-001-01
  // TRACE: US-S1-F04-001 AC-S1-F04-001-05
  // TRACE: US-S1-F04-001 AC-S1-F04-001-07
  public BuildingView create(String code, String address, Integer floorCount) {
    UUID by = actor.requireHousingManager();
    return write.run(() -> {
      Building building = Building.create(UUID.randomUUID(), code, address, floorCount);
      if (queries.buildingCodeTaken(building.code(), building.id())) {
        throw new HousingRuleException(HousingError.BUILDING_CODE_TAKEN);
      }
      long version = write.create(building, by, clock.instant());
      audit.record(
          AuditEntry.byUser(
              by, "BUILDING_CREATED", TARGET, building.id().toString(), null, values(building)));
      return view(building, version);
    });
  }

  // TRACE: US-S1-F04-001 AC-S1-F04-001-02
  // TRACE: US-S1-F04-001 AC-S1-F04-001-05
  // TRACE: US-S1-F04-001 AC-S1-F04-001-06
  // TRACE: US-S1-F04-001 AC-S1-F04-001-08
  public Outcome<BuildingView> edit(
      UUID id, Long version, String code, String address, Integer floorCount) {
    UUID by = actor.requireHousingManager();
    return write.run(() -> {
      Versioned<Building> stored = locked(id);
      HousingVersions.requireVersion(stored.version(), version);
      Building building = stored.value();
      long highestUsedFloor = floorCount == null ? 0 : queries.highestUsedFloor(id);
      Changes changes = building.edit(code, address, floorCount, highestUsedFloor);
      if (changes.isEmpty()) {
        return Outcome.unchanged(view(building, stored.version()));
      }
      if (changes.contains("code") && queries.buildingCodeTaken(building.code(), id)) {
        throw new HousingRuleException(HousingError.BUILDING_CODE_TAKEN);
      }
      long updatedVersion = write.update(building, by, clock.instant());
      audit.record(
          AuditEntry.byUser(
              by,
              "BUILDING_UPDATED",
              TARGET,
              id.toString(),
              changes.oldValues(),
              changes.newValues()));
      return Outcome.changed(view(building, updatedVersion));
    });
  }

  // TRACE: US-S1-F04-001 AC-S1-F04-001-03
  // TRACE: US-S1-F04-001 AC-S1-F04-001-05
  // TRACE: US-S1-F04-001 AC-S1-F04-001-06
  public Outcome<BuildingView> deactivate(UUID id) {
    UUID by = actor.requireHousingManager();
    return write.run(() -> {
      Versioned<Building> stored = locked(id);
      Building building = stored.value();
      String before = building.status().name();
      if (!building.deactivate(queries.buildingHasNonInactiveRoom(id))) {
        return Outcome.unchanged(view(building, stored.version()));
      }
      return Outcome.changed(statusChanged(building, before, by, "BUILDING_DEACTIVATED"));
    });
  }

  // TRACE: US-S1-F04-001 AC-S1-F04-001-03
  // TRACE: US-S1-F04-001 AC-S1-F04-001-05
  public Outcome<BuildingView> reactivate(UUID id) {
    UUID by = actor.requireHousingManager();
    return write.run(() -> {
      Versioned<Building> stored = locked(id);
      Building building = stored.value();
      String before = building.status().name();
      if (!building.reactivate()) {
        return Outcome.unchanged(view(building, stored.version()));
      }
      return Outcome.changed(statusChanged(building, before, by, "BUILDING_REACTIVATED"));
    });
  }

  // TRACE: US-S1-F04-001 AC-S1-F04-001-04
  // TRACE: US-S1-F04-001 AC-S1-F04-001-05
  // TRACE: US-S1-F04-001 AC-S1-F04-001-06
  public void delete(UUID id) {
    UUID by = actor.requireHousingManager();
    write.run(() -> {
      Building building = locked(id).value();
      building.requireDeletable(queries.buildingHasAnyRoom(id));
      write.softDeleteBuilding(id, by, clock.instant());
      audit.record(
          AuditEntry.byUser(
              by,
              "BUILDING_DELETED",
              TARGET,
              id.toString(),
              Map.of("deleted", false),
              Map.of("deleted", true)));
      return null;
    });
  }

  private BuildingView statusChanged(Building building, String before, UUID by, String eventType) {
    long updatedVersion = write.update(building, by, clock.instant());
    audit.record(
        AuditEntry.byUser(
            by,
            eventType,
            TARGET,
            building.id().toString(),
            Map.of("status", before),
            Map.of("status", building.status().name())));
    return view(building, updatedVersion);
  }

  private Versioned<Building> locked(UUID id) {
    return buildings
        .findForUpdate(id)
        .orElseThrow(() -> new HousingRuleException(HousingError.NOT_FOUND));
  }

  private static Map<String, Object> values(Building building) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("code", building.code());
    values.put("address", building.address());
    values.put("floorCount", building.floorCount());
    values.put("status", building.status().name());
    return values;
  }

  static BuildingView view(Building building, long version) {
    return new BuildingView(
        building.id(),
        building.code(),
        building.address(),
        building.floorCount(),
        building.status(),
        version);
  }
}
