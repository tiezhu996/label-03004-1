package com.microgrid.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("grid_status")
public class GridStatus {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String mode;
    private BigDecimal voltage;
    private BigDecimal frequency;
    private BigDecimal phaseAngle;
    private BigDecimal gridPower;
    private BigDecimal pccVoltage;
    private BigDecimal pccCurrent;
    private LocalDateTime recordTime;
}
