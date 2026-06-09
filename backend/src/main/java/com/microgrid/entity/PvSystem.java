package com.microgrid.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("pv_system")
public class PvSystem {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private BigDecimal capacity;
    private BigDecimal efficiency;
    private Integer panelCount;
    private BigDecimal tiltAngle;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
