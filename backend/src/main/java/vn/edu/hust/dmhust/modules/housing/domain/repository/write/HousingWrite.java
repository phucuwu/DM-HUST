package vn.edu.hust.dmhust.modules.housing.domain.repository.write;

import java.util.function.Supplier;
import vn.edu.hust.dmhust.modules.housing.domain.entity.BuildingEntity;
import vn.edu.hust.dmhust.modules.housing.domain.entity.CapacityVersionEntity;
import vn.edu.hust.dmhust.modules.housing.domain.entity.RentPriceEntity;
import vn.edu.hust.dmhust.modules.housing.domain.entity.RoomEntity;
import vn.edu.hust.dmhust.modules.housing.domain.entity.RoomTypeEntity;
import vn.edu.hust.dmhust.modules.housing.domain.entity.TypeAssociationEntity;

/** Transaction and persistence boundary, using the housing datasource and transaction manager. */
public interface HousingWrite {
  <T> T run(Supplier<T> work);

  void persist(BuildingEntity entity);

  void persist(RoomEntity entity);

  void persist(RoomTypeEntity entity);

  void persist(CapacityVersionEntity entity);

  void persist(RentPriceEntity entity);

  void persist(TypeAssociationEntity entity);

  void flush();
}
