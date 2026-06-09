package com.microgrid.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.util.Map;

@Data
public class StrategyDTO {
    @NotBlank(message = "名称不能为空")
    @Size(min = 2, max = 50, message = "名称长度应在2-50个字符之间")
    private String name;

    @NotBlank(message = "类型不能为空")
    @Pattern(regexp = "^(PID|MPC|RULE_BASED|DROOP|ECONOMIC)$", message = "类型必须是PID、MPC、RULE_BASED、DROOP或ECONOMIC")
    private String type;

    @Size(max = 500, message = "描述长度不能超过500个字符")
    private String description;

    private Map<String, Object> parameters;
}
