package com.zerotrust.console.service;

import com.zerotrust.console.dto.AccessLogQuery;
import com.zerotrust.console.dto.AccessStats;
import com.zerotrust.console.entity.AccessLog;
import com.zerotrust.console.repository.AccessLogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock
    private AccessLogRepository accessLogRepository;

    @InjectMocks
    private AuditService auditService;

    @Test
    void testSaveLog() {
        AccessLog log = createAccessLog(1L, "testuser", true);

        when(accessLogRepository.save(any(AccessLog.class))).thenReturn(log);

        auditService.saveLog(log);

        verify(accessLogRepository).save(log);
    }

    @Test
    void testGetStats() {
        when(accessLogRepository.countByTimestampAfter(any(LocalDateTime.class))).thenReturn(100L);
        when(accessLogRepository.countByAllowedFalseAndTimestampAfter(any(LocalDateTime.class))).thenReturn(20L);

        AccessStats stats = auditService.getStats();

        assertEquals(100L, stats.getTotal());
        assertEquals(80L, stats.getAllowed());
        assertEquals(20L, stats.getDenied());
    }

    @Test
    void testGetRecentDenied() {
        List<AccessLog> deniedLogs = Arrays.asList(
            createAccessLog(1L, "user1", false),
            createAccessLog(2L, "user2", false)
        );

        when(accessLogRepository.findByAllowedFalseOrderByTimestampDesc(any(PageRequest.class)))
            .thenReturn(deniedLogs);

        List<AccessLog> result = auditService.getRecentDenied(10);

        assertEquals(2, result.size());
        assertFalse(result.get(0).isAllowed());
    }

    @Test
    void testQueryLogs() {
        List<AccessLog> logs = Arrays.asList(
            createAccessLog(1L, "testuser", true),
            createAccessLog(2L, "testuser", false)
        );
        Page<AccessLog> page = new PageImpl<>(logs);

        when(accessLogRepository.findByFilters(any(), any(), any(), any(), any(), any(Pageable.class)))
            .thenReturn(page);

        AccessLogQuery query = new AccessLogQuery();
        query.setUsername("testuser");
        query.setPage(0);
        query.setSize(10);

        Page<AccessLog> result = auditService.queryLogs(query);

        assertEquals(2, result.getTotalElements());
    }

    private AccessLog createAccessLog(Long id, String username, boolean allowed) {
        AccessLog log = new AccessLog();
        log.setId(id);
        log.setUsername(username);
        log.setAllowed(allowed);
        log.setTimestamp(LocalDateTime.now());
        log.setAppName("test-app");
        log.setSourceIp("192.168.1.1");
        log.setMethod("GET");
        log.setPath("/api/test");
        return log;
    }
}
