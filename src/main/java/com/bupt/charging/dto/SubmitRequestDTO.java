package com.bupt.charging.dto;

import com.bupt.charging.entity.PileType;
import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 提交充电请求 DTO
 */
@Data
public class SubmitRequestDTO {

    @NotNull(message = "请选择车辆")
    private Long vehicleId;

    @NotNull(message = "请选择充电类型")
    private PileType pileType;

    /** 请求充电量（kWh），若不填则使用默认值 */
    private Double requestedKwh;
}
