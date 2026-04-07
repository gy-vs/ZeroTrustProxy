package com.zerotrust.console.controller;

import com.zerotrust.console.dto.AccessLogDTO;
import com.zerotrust.console.dto.AccessLogQuery;
import com.zerotrust.console.dto.AccessStats;
import com.zerotrust.console.entity.AccessLog;
import com.zerotrust.console.service.AuditService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.io.PrintWriter;
import java.time.format.DateTimeFormatter;
import java.util.List;

@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AuditService auditService;
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @GetMapping("/logs")
    public ResponseEntity<Page<AccessLog>> queryLogs(AccessLogQuery query) {
        return ResponseEntity.ok(auditService.queryLogs(query));
    }

    @GetMapping("/export")
    public void exportLogs(AccessLogQuery query, HttpServletResponse response) throws IOException {
        List<AccessLog> logs = auditService.exportLogs(query);
        
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=access_logs_export.csv");
        response.setCharacterEncoding("UTF-8");
        
        PrintWriter writer = response.getWriter();
        // BOM for Excel UTF-8 compatibility
        writer.write('\ufeff');
        writer.println("时间,用户,应用,来源IP,方法,路径,状态码,延迟(ms),结果,拒绝原因");
        
        for (AccessLog log : logs) {
            writer.println(String.format("%s,%s,%s,%s,%s,\"%s\",%d,%d,%s,\"%s\"",
                    log.getTimestamp() != null ? log.getTimestamp().format(FORMATTER) : "",
                    escapeCsv(log.getUsername()),
                    escapeCsv(log.getAppName()),
                    escapeCsv(log.getSourceIp()),
                    escapeCsv(log.getMethod()),
                    escapeCsv(log.getPath()),
                    log.getStatusCode(),
                    log.getLatencyMs(),
                    log.isAllowed() ? "允许" : "拒绝",
                    escapeCsv(log.getDenyReason())
            ));
        }
        writer.flush();
    }

    private String escapeCsv(String value) {
        if (value == null) return "";
        return value.replace("\"", "\"\"");
    }

    @GetMapping("/stats")
    public ResponseEntity<AccessStats> getStats() {
        return ResponseEntity.ok(auditService.getStats());
    }

    @GetMapping("/recent-denied")
    public ResponseEntity<List<AccessLog>> getRecentDenied(@RequestParam(defaultValue = "10") int limit) {
        return ResponseEntity.ok(auditService.getRecentDenied(limit));
    }

    @PostMapping("/receive")
    public ResponseEntity<Void> receiveLog(@RequestBody AccessLogDTO dto) {
        AccessLog log = new AccessLog();
        log.setUserId(dto.getUserId());
        log.setUsername(dto.getUsername());
        log.setSourceIp(dto.getSourceIp());
        log.setMethod(dto.getMethod());
        log.setPath(dto.getPath());
        log.setAppName(dto.getAppName());
        log.setStatusCode(dto.getStatusCode());
        log.setLatencyMs(dto.getLatencyMs());
        log.setUserAgent(dto.getUserAgent());
        log.setAllowed(dto.isAllowed());
        log.setDenyReason(dto.getDenyReason());
        log.setTimestamp(dto.getTimestampAsLocalDateTime());
        auditService.saveLog(log);
        return ResponseEntity.ok().build();
    }
}
