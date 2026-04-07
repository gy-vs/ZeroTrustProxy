package com.zerotrust.console.service;

import com.zerotrust.console.dto.AccessLogQuery;
import com.zerotrust.console.dto.AccessStats;
import com.zerotrust.console.entity.AccessLog;
import com.zerotrust.console.repository.AccessLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final AccessLogRepository accessLogRepository;

    public Page<AccessLog> queryLogs(AccessLogQuery query) {
        Pageable pageable = PageRequest.of(query.getPage(), query.getSize(), Sort.by("timestamp").descending());
        return accessLogRepository.findByFilters(
                query.getUsername(),
                query.getAppName(),
                query.getStartTime(),
                query.getEndTime(),
                query.getAllowed(),
                pageable
        );
    }

    public List<AccessLog> exportLogs(AccessLogQuery query) {
        return accessLogRepository.findAllByFilters(
                query.getUsername(),
                query.getAppName(),
                query.getStartTime(),
                query.getEndTime(),
                query.getAllowed(),
                Sort.by("timestamp").descending()
        );
    }

    public AccessStats getStats() {
        LocalDateTime since = LocalDateTime.now().minusDays(7);
        long total = accessLogRepository.countByTimestampAfter(since);
        long denied = accessLogRepository.countByAllowedFalseAndTimestampAfter(since);
        return new AccessStats(total, total - denied, denied);
    }

    public List<AccessLog> getRecentDenied(int limit) {
        return accessLogRepository.findByAllowedFalseOrderByTimestampDesc(PageRequest.of(0, limit));
    }

    public void saveLog(AccessLog log) {
        accessLogRepository.save(log);
    }
}
