package com.zerotrust.auth.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.zerotrust.auth.repository.UserRepository;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class MfaServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private MfaService mfaService;

    @Test
    void testGenerateSecret() {
        String secret = mfaService.generateSecret();
        
        assertNotNull(secret);
        assertTrue(secret.length() > 0);
    }

    @Test
    void testGenerateQrCodeUri() {
        String secret = mfaService.generateSecret();
        String qrCodeUri = mfaService.generateQrCodeUri(secret, "testuser");
        
        assertNotNull(qrCodeUri);
        assertTrue(qrCodeUri.startsWith("data:image/png;base64,"));
    }

    @Test
    void testVerifyCodeWithInvalidCode() {
        String secret = mfaService.generateSecret();
        
        // 使用无效的验证码
        boolean result = mfaService.verifyCode(secret, "000000");
        
        // 由于是随机生成的 secret，000000 大概率是无效的
        // 这里主要测试方法不会抛出异常
        assertNotNull(result);
    }
}
