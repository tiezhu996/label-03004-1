package com.microgrid.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("dispatch_record")
public class DispatchRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String action;
    private String targetType;
    private Long targetId;
    private BigDecimal beforeValue;
    private BigDecimal afterValue;
    private String reason;
    private LocalDateTime createTime;
}
