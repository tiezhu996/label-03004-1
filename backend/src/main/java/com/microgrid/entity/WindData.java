package com.microgrid.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("wind_data")
public class WindData {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long windId;
    private BigDecimal power;
    private BigDecimal windSpeed;
    private BigDecimal windDirection;
    private BigDecimal rpm;
    private BigDecimal voltage;
    private BigDecimal currentVal;
    private LocalDateTime recordTime;
}
