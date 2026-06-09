package com.microgrid.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("load_data")
public class LoadData {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long loadId;
    private BigDecimal power;
    private BigDecimal voltage;
    private BigDecimal currentVal;
    private BigDecimal powerFactor;
    private LocalDateTime recordTime;
}
