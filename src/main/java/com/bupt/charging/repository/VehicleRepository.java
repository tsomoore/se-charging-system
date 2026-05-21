package com.bupt.charging.repository;

import com.bupt.charging.entity.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    /** 按车牌号查 */
    Optional<Vehicle> findByPlateNumber(String plateNumber);

    /** 查某车主的所有车辆 */
    List<Vehicle> findByOwnerId(Long ownerId);

    /** 车牌号是否存在 */
    boolean existsByPlateNumber(String plateNumber);
}
