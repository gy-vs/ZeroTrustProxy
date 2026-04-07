package com.zerotrust.auth.service;

import com.zerotrust.auth.entity.OAuthClient;
import com.zerotrust.auth.repository.OAuthClientRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OAuth2ServiceTest {

    @Mock
    private OAuthClientRepository clientRepository;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @InjectMocks
    private OAuth2Service oauth2Service;

    @Test
    void testValidateClient_Success() {
        OAuthClient client = new OAuthClient();
        client.setClientId("test-client");
        client.setClientSecret("secret");
        client.setRedirectUri("http://localhost/callback");

        when(clientRepository.findByClientId("test-client")).thenReturn(Optional.of(client));

        boolean result = oauth2Service.validateClient("test-client", "http://localhost/callback");

        assertTrue(result);
    }

    @Test
    void testValidateClient_InvalidRedirectUri() {
        OAuthClient client = new OAuthClient();
        client.setClientId("test-client");
        client.setRedirectUri("http://localhost/callback");

        when(clientRepository.findByClientId("test-client")).thenReturn(Optional.of(client));

        boolean result = oauth2Service.validateClient("test-client", "http://evil.com/callback");

        assertFalse(result);
    }

    @Test
    void testValidateClient_ClientNotFound() {
        when(clientRepository.findByClientId("unknown")).thenReturn(Optional.empty());

        boolean result = oauth2Service.validateClient("unknown", "http://localhost/callback");

        assertFalse(result);
    }

    @Test
    void testGenerateAuthorizationCode() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        String code = oauth2Service.generateAuthorizationCode("test-client", 1L, "http://localhost/callback", "state123");

        assertNotNull(code);
        assertTrue(code.length() > 0);
        verify(valueOperations).set(anyString(), anyString(), anyLong(), any());
    }

    @Test
    void testValidateAuthorizationCode_Valid() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(anyString())).thenReturn("1:test-client:http://localhost/callback");

        OAuth2Service.AuthCodeData data = oauth2Service.validateAuthorizationCode("valid-code", "test-client", "http://localhost/callback");

        assertNotNull(data);
        assertEquals(1L, data.getUserId());
        assertEquals("test-client", data.getClientId());
    }

    @Test
    void testValidateAuthorizationCode_Invalid() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(anyString())).thenReturn(null);

        OAuth2Service.AuthCodeData data = oauth2Service.validateAuthorizationCode("invalid-code", "test-client", "http://localhost/callback");

        assertNull(data);
    }

    @Test
    void testGetClient_Found() {
        OAuthClient client = new OAuthClient();
        client.setClientId("test-client");
        client.setName("Test Client");

        when(clientRepository.findByClientId("test-client")).thenReturn(Optional.of(client));

        Optional<OAuthClient> result = oauth2Service.getClient("test-client");

        assertTrue(result.isPresent());
        assertEquals("Test Client", result.get().getName());
    }
}
