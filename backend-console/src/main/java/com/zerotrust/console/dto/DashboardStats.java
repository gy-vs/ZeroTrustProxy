package com.zerotrust.console.dto;

import lombok.Builder;
import lombok.Data;
import java.util.List;
import java.util.Map;

@Data
@Builder
public class DashboardStats {
    private long totalAccess;
    private long allowedAccess;
    private long deniedAccess;
    private long activeApps;
    private long activePolicies;
    private List<Map<String, Object>> accessTrend;
    private List<Map<String, Object>> topDeniedReasons;
    private List<Map<String, Object>> topApps;
}
