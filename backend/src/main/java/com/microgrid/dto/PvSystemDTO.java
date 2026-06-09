package com.microgrid.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class PvSystemDTO {
    @NotBlank(message = "名称不能为空")
    @Size(min = 2, max = 50, message = "名称长度应在2-50个字符之间")
    private String name;

    @NotNull(message = "容量不能为空")
    @DecimalMin(value = "0.1", message = "容量不能小于0.1kW")
    @DecimalMax(value = "100000", message = "容量不能超过100000kW")
    private BigDecimal capacity;

    @DecimalMin(value = "0.05", message = "效率不能低于5%")
    @DecimalMax(value = "0.5", message = "效率不能超过50%")
    private BigDecimal efficiency;

    @Min(value = 1, message = "组件数量不能小于1")
    @Max(value = 100000, message = "组件数量不能超过100000")
    private Integer panelCount;

    @DecimalMin(value = "0", message = "倾斜角不能为负")
    @DecimalMax(value = "90", message = "倾斜角不能超过90度")
    private BigDecimal tiltAngle;

    @Pattern(regexp = "^(RUNNING|STOPPED|MAINTENANCE|FAULT)$", message = "状态必须是RUNNING、STOPPED、MAINTENANCE或FAULT")
    private String status;
}
