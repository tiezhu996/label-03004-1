package com.microgrid.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("sys_load")
public class Load {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String type;
    private BigDecimal ratedPower;
    private Integer priority;
    private Integer isSheddable;
    private Integer isImpact;
    private BigDecimal impactPeakPower;
    private Integer impactDuration;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
