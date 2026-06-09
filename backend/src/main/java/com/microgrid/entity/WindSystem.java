package com.microgrid.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("wind_system")
public class WindSystem {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private BigDecimal capacity;
    private BigDecimal cutInSpeed;
    private BigDecimal ratedSpeed;
    private BigDecimal cutOutSpeed;
    private BigDecimal hubHeight;
    private BigDecimal rotorDiameter;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
