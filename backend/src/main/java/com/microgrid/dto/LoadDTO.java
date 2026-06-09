package com.microgrid.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class LoadDTO {
    @NotBlank(message = "名称不能为空")
    @Size(min = 2, max = 50, message = "名称长度应在2-50个字符之间")
    private String name;

    @NotBlank(message = "类型不能为空")
    @Pattern(regexp = "^(PRODUCTION|OFFICE|LIGHTING|CHARGING|HVAC|OTHER)$", message = "类型必须是PRODUCTION、OFFICE、LIGHTING、CHARGING、HVAC或OTHER")
    private String type;

    @NotNull(message = "额定功率不能为空")
    @DecimalMin(value = "0.1", message = "额定功率不能小于0.1kW")
    @DecimalMax(value = "10000", message = "额定功率不能超过10000kW")
    private BigDecimal ratedPower;

    @Min(value = 1, message = "优先级不能小于1")
    @Max(value = 10, message = "优先级不能超过10")
    private Integer priority;

    @Min(value = 0, message = "可切除标志必须是0或1")
    @Max(value = 1, message = "可切除标志必须是0或1")
    private Integer isSheddable;

    @Min(value = 0, message = "冲击负载标志必须是0或1")
    @Max(value = 1, message = "冲击负载标志必须是0或1")
    private Integer isImpact;

    @DecimalMin(value = "0", message = "冲击峰值功率不能为负")
    @DecimalMax(value = "50000", message = "冲击峰值功率不能超过50000kW")
    private BigDecimal impactPeakPower;

    @Min(value = 1, message = "冲击持续时间不能小于1秒")
    @Max(value = 3600, message = "冲击持续时间不能超过3600秒")
    private Integer impactDuration;
}
