package com.bupt.charging.service;

import com.bupt.charging.entity.User;
import com.bupt.charging.entity.Vehicle;
import com.bupt.charging.repository.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * VehicleService 单元测试 — 车辆管理
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("VehicleService — 车辆管理服务")
class VehicleServiceTest {

    @Mock private VehicleRepository vehicleRepository;

    @InjectMocks
    private VehicleService vehicleService;

    private User owner;
    private Vehicle vehicle;

    @BeforeEach
    void setUp() {
        owner = new User();
        owner.setId(10L);
        owner.setUsername("car_owner");
        owner.setName("张三");

        vehicle = new Vehicle();
        vehicle.setId(100L);
        vehicle.setPlateNumber("京A12345");
        vehicle.setVehicleModel("特斯拉 Model 3");
        vehicle.setOwner(owner);
    }

    // ==================== findByPlateNumber ====================

    @Test
    @DisplayName("按车牌号查询 — 找到返回车辆")
    void testFindByPlateNumber_Found_ReturnsVehicle() {
        when(vehicleRepository.findByPlateNumber("京A12345")).thenReturn(Optional.of(vehicle));
        assertThat(vehicleService.findByPlateNumber("京A12345")).isPresent();
    }

    @Test
    @DisplayName("按车牌号查询 — 未找到返回空")
    void testFindByPlateNumber_NotFound_ReturnsEmpty() {
        when(vehicleRepository.findByPlateNumber("京B99999")).thenReturn(Optional.empty());
        assertThat(vehicleService.findByPlateNumber("京B99999")).isEmpty();
    }

    // ==================== findById ====================

    @Test
    @DisplayName("按ID查询 — 找到返回车辆")
    void testFindById_Found_ReturnsVehicle() {
        when(vehicleRepository.findById(vehicle.getId())).thenReturn(Optional.of(vehicle));
        assertThat(vehicleService.findById(vehicle.getId())).isPresent();
    }

    @Test
    @DisplayName("按ID查询 — 未找到返回空")
    void testFindById_NotFound_ReturnsEmpty() {
        when(vehicleRepository.findById(999L)).thenReturn(Optional.empty());
        assertThat(vehicleService.findById(999L)).isEmpty();
    }

    // ==================== findByOwnerId ====================

    @Test
    @DisplayName("按车主查询 — 找到返回车辆列表")
    void testFindByOwnerId_Found_ReturnsVehicleList() {
        when(vehicleRepository.findByOwnerId(owner.getId())).thenReturn(List.of(vehicle));
        assertThat(vehicleService.findByOwnerId(owner.getId())).hasSize(1);
    }

    @Test
    @DisplayName("按车主查询 — 无车辆返回空列表")
    void testFindByOwnerId_NoVehicle_ReturnsEmpty() {
        when(vehicleRepository.findByOwnerId(99L)).thenReturn(List.of());
        assertThat(vehicleService.findByOwnerId(99L)).isEmpty();
    }

    // ==================== existsByPlateNumber ====================

    @Test
    @DisplayName("车牌号存在检查 — 存在返回true")
    void testExistsByPlateNumber_Exists_ReturnsTrue() {
        when(vehicleRepository.existsByPlateNumber("京A12345")).thenReturn(true);
        assertThat(vehicleService.existsByPlateNumber("京A12345")).isTrue();
    }

    @Test
    @DisplayName("车牌号存在检查 — 不存在返回false")
    void testExistsByPlateNumber_NotExists_ReturnsFalse() {
        when(vehicleRepository.existsByPlateNumber("京B99999")).thenReturn(false);
        assertThat(vehicleService.existsByPlateNumber("京B99999")).isFalse();
    }

    // ==================== registerVehicle ====================

    @Test
    @DisplayName("注册车辆 — 正常保存并返回")
    void testRegisterVehicle_Success_ReturnsSaved() {
        when(vehicleRepository.save(any(Vehicle.class))).thenReturn(vehicle);

        Vehicle result = vehicleService.registerVehicle("京A12345", "特斯拉 Model 3", owner);

        assertThat(result).isEqualTo(vehicle);
        assertThat(result.getOwner()).isEqualTo(owner);
    }

    // ==================== addVehicle ====================

    @Test
    @DisplayName("添加车辆 — 成功注册新车")
    void testAddVehicle_NewPlate_RegistersSuccess() {
        when(vehicleRepository.existsByPlateNumber("京A12345")).thenReturn(false);
        when(vehicleRepository.save(any(Vehicle.class))).thenReturn(vehicle);

        Vehicle result = vehicleService.addVehicle(owner, "京A12345", "特斯拉 Model 3");

        assertThat(result).isEqualTo(vehicle);
    }

    @Test
    @DisplayName("添加车辆 — 重复车牌号抛出异常")
    void testAddVehicle_DuplicatePlate_Throws() {
        when(vehicleRepository.existsByPlateNumber("京A12345")).thenReturn(true);

        assertThrows(IllegalArgumentException.class,
                () -> vehicleService.addVehicle(owner, "京A12345", "特斯拉 Model 3"));
    }

    // ==================== deleteVehicle ====================

    @Test
    @DisplayName("删除车辆 — 成功删除")
    void testDeleteVehicle_OwnVehicle_Deletes() {
        when(vehicleRepository.findById(vehicle.getId())).thenReturn(Optional.of(vehicle));
        doNothing().when(vehicleRepository).delete(vehicle);

        vehicleService.deleteVehicle(vehicle.getId(), owner);

        verify(vehicleRepository).delete(vehicle);
    }

    @Test
    @DisplayName("删除车辆 — 车辆不存在抛出异常")
    void testDeleteVehicle_NotFound_Throws() {
        when(vehicleRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> vehicleService.deleteVehicle(999L, owner));
    }

    @Test
    @DisplayName("删除车辆 — 无权限抛出异常")
    void testDeleteVehicle_NotOwner_Throws() {
        User otherOwner = new User();
        otherOwner.setId(999L);

        when(vehicleRepository.findById(vehicle.getId())).thenReturn(Optional.of(vehicle));

        assertThrows(IllegalArgumentException.class,
                () -> vehicleService.deleteVehicle(vehicle.getId(), otherOwner));
    }

    @Test
    @DisplayName("删除车辆 — 有关联充电记录抛出异常")
    void testDeleteVehicle_HasChargingRecords_Throws() {
        when(vehicleRepository.findById(vehicle.getId())).thenReturn(Optional.of(vehicle));
        doThrow(new DataIntegrityViolationException("FK约束")).when(vehicleRepository).delete(vehicle);

        assertThrows(IllegalArgumentException.class,
                () -> vehicleService.deleteVehicle(vehicle.getId(), owner));
    }
}
