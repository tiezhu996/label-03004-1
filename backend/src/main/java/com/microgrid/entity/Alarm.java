package com.microgrid.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("sys_alarm")
public class Alarm {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String level;
    private String source;
    private Long sourceId;
    private String message;
    private String status;
    private String ackUser;
    private LocalDateTime ackTime;
    private LocalDateTime createTime;
}
