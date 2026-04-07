package com.zerotrust.console.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.util.List;

@Data
public class PolicyDTO {
    @NotBlank(message = "策略名称不能为空")
    private String name;
    
    @NotBlank(message = "应用名称不能为空")
    private String appName;
    
    @NotNull(message = "允许的用户组不能为空")
    private List<String> allowedGroups;
    
    private List<String> allowedCidrs;
    private boolean requireMfa;
    private int priority;
}
