package com.zerotrust.auth.service;

import com.zerotrust.auth.entity.AuditLog;
import com.zerotrust.auth.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public void logLoginSuccess(Long userId, String username) {
        saveLog("LOGIN_SUCCESS", userId, username, null);
    }

    public void logLoginFailure(String username, String reason) {
        saveLog("LOGIN_FAILURE", null, username, reason);
    }

    public void logMfaVerify(Long userId, boolean success) {
        saveLog(success ? "MFA_SUCCESS" : "MFA_FAILURE", userId, null, null);
    }

    public void logTokenIssued(Long userId, String tokenType) {
        saveLog("TOKEN_ISSUED", userId, null, tokenType);
    }

    public void logTokenRevoked(Long userId) {
        saveLog("TOKEN_REVOKED", userId, null, null);
    }

    private void saveLog(String action, Long userId, String username, String detail) {
        AuditLog auditLog = new AuditLog();
        auditLog.setAction(action);
        auditLog.setUserId(userId);
        auditLog.setUsername(username);
        auditLog.setDetail(detail);
        auditLogRepository.save(auditLog);
        log.info("[AUDIT] action={} userId={} username={}", action, userId, username);
    }
}
