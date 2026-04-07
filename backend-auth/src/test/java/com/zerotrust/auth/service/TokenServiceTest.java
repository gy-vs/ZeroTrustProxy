package com.zerotrust.auth.service;

import com.zerotrust.auth.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TokenServiceTest {

    @Mock
    private JwksService jwksService;

    @InjectMocks
    private TokenService tokenService;

    private KeyPair keyPair;

    @BeforeEach
    void setUp() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();

        ReflectionTestUtils.setField(tokenService, "accessTokenExpiration", 3600L);
        ReflectionTestUtils.setField(tokenService, "refreshTokenExpiration", 604800L);
        ReflectionTestUtils.setField(tokenService, "issuer", "test-issuer");
    }

    @Test
    void testGenerateAccessToken() {
        when(jwksService.getKeyPair()).thenReturn(keyPair);
        when(jwksService.getKeyId()).thenReturn("test-key-id");

        User user = new User();
        user.setId(1L);
        user.setUsername("testuser");
        user.setEmail("test@example.com");
        user.setGroups(new HashSet<>());

        String token = tokenService.generateAccessToken(user, true);

        assertNotNull(token);
        assertTrue(token.split("\\.").length == 3); // JWT 格式验证
    }

    @Test
    void testGenerateRefreshToken() {
        when(jwksService.getKeyPair()).thenReturn(keyPair);
        when(jwksService.getKeyId()).thenReturn("test-key-id");

        User user = new User();
        user.setId(1L);
        user.setUsername("testuser");
        user.setGroups(new HashSet<>());

        String token = tokenService.generateRefreshToken(user);

        assertNotNull(token);
        assertTrue(token.split("\\.").length == 3);
    }

    @Test
    void testGenerateIdToken() {
        when(jwksService.getKeyPair()).thenReturn(keyPair);
        when(jwksService.getKeyId()).thenReturn("test-key-id");

        User user = new User();
        user.setId(1L);
        user.setUsername("testuser");
        user.setEmail("test@example.com");
        user.setGroups(new HashSet<>());

        String token = tokenService.generateIdToken(user, "test-nonce");

        assertNotNull(token);
        assertTrue(token.split("\\.").length == 3);
    }
}
