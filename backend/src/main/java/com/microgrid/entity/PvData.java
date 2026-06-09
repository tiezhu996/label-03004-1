package com.microgrid.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("pv_data")
public class PvData {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long pvId;
    private BigDecimal power;
    private BigDecimal irradiance;
    private BigDecimal temperature;
    private BigDecimal voltage;
    private BigDecimal currentVal;
    private LocalDateTime recordTime;
}
