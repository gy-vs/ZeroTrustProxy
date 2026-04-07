package com.zerotrust.console.dto;

import lombok.Builder;
import lombok.Data;
import java.util.List;

@Data
@Builder
public class PolicyResponse {
    private String name;
    private List<String> allowedGroups;
    private List<String> allowedCidrs;
    private boolean requireMfa;
    private int priority;
    private boolean enabled;
}
