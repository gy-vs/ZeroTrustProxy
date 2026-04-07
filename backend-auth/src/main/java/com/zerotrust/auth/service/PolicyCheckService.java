package com.zerotrust.auth.service;

import com.zerotrust.auth.entity.User;
import com.zerotrust.auth.entity.UserGroup;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.List;

@Slf4j
@Service
public class PolicyCheckService {

    @Value("${console.url:http://backend-console:9001}")
    private String consoleUrl;

    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * 检查用户是否有权限访问指定应用
     */
    public PolicyCheckResult checkAccess(User user, String appName) {
        if (appName == null || appName.isEmpty()) {
            return PolicyCheckResult.allowed();
        }
        
        try {
            // 获取应用策略
            String url = consoleUrl + "/api/policies/app/" + appName;
            log.info("Checking policy for app: {} at {}", appName, url);
            PolicyResponse[] policies = restTemplate.getForObject(url, PolicyResponse[].class);
            
            if (policies == null || policies.length == 0) {
                log.info("No policies found for app: {}", appName);
                return PolicyCheckResult.allowed();
            }

            // 找到优先级最高的启用策略
            PolicyResponse bestPolicy = null;
            for (PolicyResponse p : policies) {
                if (p.isEnabled()) {
                    if (bestPolicy == null || p.getPriority() > bestPolicy.getPriority()) {
                        bestPolicy = p;
                    }
                }
            }

            if (bestPolicy == null) {
                return PolicyCheckResult.allowed();
            }

            log.info("Found policy: {} with allowedGroups: {}", bestPolicy.getName(), bestPolicy.getAllowedGroups());

            // 检查用户组
            List<String> allowedGroups = bestPolicy.getAllowedGroups();
            if (allowedGroups != null && !allowedGroups.isEmpty()) {
                // 获取用户组名称列表
                List<String> userGroups = user.getGroups().stream()
                        .map(g -> g.getName())
                        .toList();
                log.info("User groups: {}", userGroups);
                boolean hasGroup = false;
                for (String ug : userGroups) {
                    if (allowedGroups.contains(ug)) {
                        hasGroup = true;
                        break;
                    }
                }
                if (!hasGroup) {
                    return PolicyCheckResult.denied("您没有权限访问此应用，请联系管理员");
                }
            }

            // 检查 MFA 要求
            if (bestPolicy.isRequireMfa() && !user.isMfaEnabled()) {
                return PolicyCheckResult.denied("此应用需要启用多因素认证，请先设置 MFA");
            }

            return PolicyCheckResult.allowed();
        } catch (Exception e) {
            log.warn("Policy check failed, allowing access: {}", e.getMessage());
            return PolicyCheckResult.allowed();
        }
    }

    @Data
    public static class PolicyResponse {
        private String name;
        private List<String> allowedGroups;
        private List<String> allowedCidrs;
        private boolean requireMfa;
        private int priority;
        private boolean enabled;
    }

    @Data
    public static class AppResponse {
        private Long id;
        private String name;
    }

    @Data
    public static class PolicyCheckResult {
        private boolean allowed;
        private String message;

        public static PolicyCheckResult allowed() {
            PolicyCheckResult r = new PolicyCheckResult();
            r.setAllowed(true);
            return r;
        }

        public static PolicyCheckResult denied(String message) {
            PolicyCheckResult r = new PolicyCheckResult();
            r.setAllowed(false);
            r.setMessage(message);
            return r;
        }
    }
}
