package com.microgrid.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("battery_system")
public class BatterySystem {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private BigDecimal capacity;
    private BigDecimal maxChargeRate;
    private BigDecimal maxDischargeRate;
    private BigDecimal chargeEfficiency;
    private BigDecimal dischargeEfficiency;
    private BigDecimal socMin;
    private BigDecimal socMax;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
