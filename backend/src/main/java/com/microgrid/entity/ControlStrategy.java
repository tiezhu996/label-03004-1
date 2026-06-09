package com.microgrid.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("control_strategy")
public class ControlStrategy {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String type;
    private String description;
    private String parameters;
    private Integer isActive;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
