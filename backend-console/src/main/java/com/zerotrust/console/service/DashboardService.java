package com.zerotrust.console.service;

import com.zerotrust.console.dto.DashboardStats;
import com.zerotrust.console.repository.AccessLogRepository;
import com.zerotrust.console.repository.AccessPolicyRepository;
import com.zerotrust.console.repository.ApplicationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final AccessLogRepository accessLogRepository;
    private final ApplicationRepository applicationRepository;
    private final AccessPolicyRepository policyRepository;

    public DashboardStats getStats() {
        LocalDateTime since = LocalDateTime.now().minusDays(7);
        
        long total = accessLogRepository.countByTimestampAfter(since);
        long denied = accessLogRepository.countByAllowedFalseAndTimestampAfter(since);
        long allowed = total - denied;

        long activeApps = applicationRepository.count();
        long activePolicies = policyRepository.count();

        // 访问趋势（按天统计）
        List<Map<String, Object>> trend = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDateTime dayStart = LocalDateTime.now().minusDays(i).withHour(0).withMinute(0);
            LocalDateTime dayEnd = dayStart.plusDays(1);
            long dayTotal = accessLogRepository.countByTimestampBetween(dayStart, dayEnd);
            long dayDenied = accessLogRepository.countByAllowedFalseAndTimestampBetween(dayStart, dayEnd);
            
            Map<String, Object> dayData = new HashMap<>();
            dayData.put("date", dayStart.toLocalDate().toString());
            dayData.put("total", dayTotal);
            dayData.put("allowed", dayTotal - dayDenied);
            dayData.put("denied", dayDenied);
            trend.add(dayData);
        }

        return DashboardStats.builder()
                .totalAccess(total)
                .allowedAccess(allowed)
                .deniedAccess(denied)
                .activeApps(activeApps)
                .activePolicies(activePolicies)
                .accessTrend(trend)
                .topDeniedReasons(Collections.emptyList())
                .topApps(Collections.emptyList())
                .build();
    }
}
