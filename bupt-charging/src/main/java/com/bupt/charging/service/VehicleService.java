package com.bupt.charging.service;

import com.bupt.charging.entity.User;
import com.bupt.charging.entity.Vehicle;
import com.bupt.charging.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * 车辆管理服务
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VehicleService {

    private final VehicleRepository vehicleRepository;

    public Optional<Vehicle> findByPlateNumber(String plateNumber) {
        return vehicleRepository.findByPlateNumber(plateNumber);
    }

    public Optional<Vehicle> findById(Long id) {
        return vehicleRepository.findById(id);
    }

    public List<Vehicle> findByOwnerId(Long ownerId) {
        return vehicleRepository.findByOwnerId(ownerId);
    }

    public boolean existsByPlateNumber(String plateNumber) {
        return vehicleRepository.existsByPlateNumber(plateNumber);
    }

    @Transactional
    public Vehicle registerVehicle(String plateNumber, String vehicleModel, User owner) {
        Vehicle v = new Vehicle();
        v.setPlateNumber(plateNumber);
        v.setVehicleModel(vehicleModel);
        v.setOwner(owner);
        return vehicleRepository.save(v);
    }
}
