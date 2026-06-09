package com.microgrid.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class BatterySystemDTO {
    @NotBlank(message = "名称不能为空")
    @Size(min = 2, max = 50, message = "名称长度应在2-50个字符之间")
    private String name;

    @NotNull(message = "容量不能为空")
    @DecimalMin(value = "1", message = "容量不能小于1kWh")
    @DecimalMax(value = "100000", message = "容量不能超过100000kWh")
    private BigDecimal capacity;

    @DecimalMin(value = "0", message = "最大充电功率不能为负")
    @DecimalMax(value = "10000", message = "最大充电功率不能超过10000kW")
    private BigDecimal maxChargeRate;

    @DecimalMin(value = "0", message = "最大放电功率不能为负")
    @DecimalMax(value = "10000", message = "最大放电功率不能超过10000kW")
    private BigDecimal maxDischargeRate;

    @DecimalMin(value = "0.5", message = "充电效率不能低于50%")
    @DecimalMax(value = "1.0", message = "充电效率不能超过100%")
    private BigDecimal chargeEfficiency;

    @DecimalMin(value = "0.5", message = "放电效率不能低于50%")
    @DecimalMax(value = "1.0", message = "放电效率不能超过100%")
    private BigDecimal dischargeEfficiency;

    @DecimalMin(value = "0", message = "SOC下限不能为负")
    @DecimalMax(value = "0.5", message = "SOC下限不能超过50%")
    private BigDecimal socMin;

    @DecimalMin(value = "0.5", message = "SOC上限不能低于50%")
    @DecimalMax(value = "1.0", message = "SOC上限不能超过100%")
    private BigDecimal socMax;
}
