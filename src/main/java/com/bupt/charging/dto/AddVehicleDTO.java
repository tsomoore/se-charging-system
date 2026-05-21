package com.bupt.charging.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 添加车辆 DTO
 */
@Data
public class AddVehicleDTO {

    @NotBlank(message = "请输入车牌号")
    private String plateNumber;

    private String vehicleModel;
}
