package com.microgrid.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class WindSystemDTO {
    @NotBlank(message = "名称不能为空")
    private String name;
    @NotNull(message = "容量不能为空")
    private BigDecimal capacity;
    private BigDecimal cutInSpeed;
    private BigDecimal ratedSpeed;
    private BigDecimal cutOutSpeed;
    private BigDecimal hubHeight;
    private BigDecimal rotorDiameter;
    private String status;
}
