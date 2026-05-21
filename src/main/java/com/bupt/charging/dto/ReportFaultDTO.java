package com.bupt.charging.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 报告故障 DTO
 */
@Data
public class ReportFaultDTO {

    @NotNull(message = "请选择充电桩")
    private Long pileId;

    @NotBlank(message = "请输入故障描述")
    private String description;
}
