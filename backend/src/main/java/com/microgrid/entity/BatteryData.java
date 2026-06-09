package com.microgrid.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("battery_data")
public class BatteryData {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long batteryId;
    private BigDecimal soc;
    private BigDecimal power;
    private BigDecimal voltage;
    private BigDecimal currentVal;
    private BigDecimal temperature;
    private String mode;
    private LocalDateTime recordTime;
}
