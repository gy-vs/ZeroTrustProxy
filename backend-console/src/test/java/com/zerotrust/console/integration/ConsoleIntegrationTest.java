package com.zerotrust.console.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zerotrust.console.entity.Application;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ConsoleIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void testApplicationCRUD() throws Exception {
        // 1. 创建应用
        Application app = new Application();
        app.setName("test-app-" + System.currentTimeMillis());
        app.setDescription("Test Application");
        app.setUpstream("http://localhost:8082");
        app.setPathPrefix("/test");

        MvcResult createResult = mockMvc.perform(post("/api/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(app)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(app.getName()))
                .andExpect(jsonPath("$.enabled").value(true))
                .andReturn();

        Long appId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("id").asLong();

        // 2. 获取应用
        mockMvc.perform(get("/api/applications/" + appId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(app.getName()));

        // 3. 更新应用状态
        mockMvc.perform(put("/api/applications/" + appId + "/status")
                .param("enabled", "false"))
                .andExpect(status().isOk());

        // 4. 验证状态已更新
        mockMvc.perform(get("/api/applications/" + appId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        // 5. 删除应用
        mockMvc.perform(delete("/api/applications/" + appId))
                .andExpect(status().isOk());

        // 6. 验证已删除
        mockMvc.perform(get("/api/applications/" + appId))
                .andExpect(status().isBadRequest());
    }

    @Test
    void testPolicyEndpoints() throws Exception {
        // 获取所有策略
        mockMvc.perform(get("/api/policies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void testAuditEndpoints() throws Exception {
        // 获取审计统计
        mockMvc.perform(get("/api/audit/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").exists())
                .andExpect(jsonPath("$.allowed").exists())
                .andExpect(jsonPath("$.denied").exists());

        // 获取近期拒绝记录
        mockMvc.perform(get("/api/audit/recent-denied")
                .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void testDashboardEndpoint() throws Exception {
        mockMvc.perform(get("/api/dashboard/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAccess").exists())
                .andExpect(jsonPath("$.allowedAccess").exists())
                .andExpect(jsonPath("$.deniedAccess").exists());
    }

    @Test
    void testHealthEndpoint() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void testReceiveAuditLog() throws Exception {
        String logJson = """
            {
                "userId": "1",
                "username": "testuser",
                "sourceIp": "192.168.1.1",
                "method": "GET",
                "path": "/api/test",
                "appName": "test-app",
                "statusCode": 200,
                "latencyMs": 50,
                "userAgent": "curl/7.68.0",
                "allowed": true,
                "timestamp": "2024-01-01T00:00:00"
            }
            """;

        mockMvc.perform(post("/api/audit/receive")
                .contentType(MediaType.APPLICATION_JSON)
                .content(logJson))
                .andExpect(status().isOk());
    }
}
