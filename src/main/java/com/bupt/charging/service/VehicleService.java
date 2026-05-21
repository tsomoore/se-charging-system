package com.bupt.charging.service;

import com.bupt.charging.entity.User;
import com.bupt.charging.entity.Vehicle;
import com.bupt.charging.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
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

    /** 添加车辆（REST API 别名） */
    @Transactional
    public Vehicle addVehicle(User owner, String plateNumber, String vehicleModel) {
        if (existsByPlateNumber(plateNumber)) {
            throw new IllegalArgumentException("车牌号已存在: " + plateNumber);
        }
        return registerVehicle(plateNumber, vehicleModel, owner);
    }

    /** 删除车辆 */
    @Transactional
    public void deleteVehicle(Long vehicleId, User owner) {
        Vehicle v = findById(vehicleId)
                .orElseThrow(() -> new IllegalArgumentException("车辆不存在: " + vehicleId));
        if (!v.getOwner().getId().equals(owner.getId())) {
            throw new IllegalArgumentException("无权删除他人车辆");
        }
        try {
            vehicleRepository.delete(v);
            vehicleRepository.flush(); // 立即执行 SQL，让 FK 异常在 try 块内抛出
        } catch (DataIntegrityViolationException e) {
            throw new IllegalArgumentException("该车辆有关联的充电记录，无法删除");
        }
    }
}
