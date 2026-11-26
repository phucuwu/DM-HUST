package vn.edu.hust.dmhust.modules.housing.application.building;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.housing.application.port.read.BuildingReadRepository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.BuildingRow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ReadSlice;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ReadWindow;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;

// TRACE: AC-S1-F05-002-01 BR-AUTH-04 BR-AUTH-49
@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ReadBuildingHandler {

  private final BuildingReadRepository repository;
  private final Permissions permissions;

  public ReadBuildingHandler(BuildingReadRepository repository, Permissions permissions) {
    this.repository = repository;
    this.permissions = permissions;
  }

  public Page<BuildingResult> buildings(RecordStatus status, Pageable page) {
    permissions.require(Operation.BUILDING_ROOM_DIRECTORY_READ);
    ReadSlice<BuildingRow> slice =
        repository.buildings(status == null ? null : status.name(), window(page));
    return new PageImpl<>(
        slice.items().stream().map(BuildingResult::from).toList(), page, slice.total());
  }

  public BuildingResult building(UUID id) {
    permissions.require(Operation.BUILDING_ROOM_DIRECTORY_READ);
    return repository
        .building(id)
        .map(BuildingResult::from)
        .orElseThrow(HousingError.NOT_FOUND::exception);
  }

  private static ReadWindow window(Pageable p) {
    var order = p.getSort().getOrderFor("id");
    return new ReadWindow(p.getOffset(), p.getPageSize(), order != null && order.isDescending());
  }
}
