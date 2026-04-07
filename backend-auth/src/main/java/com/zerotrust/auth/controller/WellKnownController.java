package com.zerotrust.auth.controller;

import com.zerotrust.auth.service.JwksService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/.well-known")
@RequiredArgsConstructor
public class WellKnownController {

    private final JwksService jwksService;

    @GetMapping("/openid-configuration")
    public ResponseEntity<Map<String, Object>> openidConfiguration() {
        Map<String, Object> config = new HashMap<>();
        config.put("issuer", "http://localhost:9000");
        config.put("authorization_endpoint", "http://localhost:9000/oauth2/authorize");
        config.put("token_endpoint", "http://localhost:9000/oauth2/token");
        config.put("jwks_uri", "http://localhost:9000/.well-known/jwks.json");
        config.put("response_types_supported", new String[]{"code"});
        config.put("grant_types_supported", new String[]{"authorization_code", "refresh_token"});
        config.put("subject_types_supported", new String[]{"public"});
        config.put("id_token_signing_alg_values_supported", new String[]{"RS256"});
        config.put("scopes_supported", new String[]{"openid", "profile", "email"});
        return ResponseEntity.ok(config);
    }

    @GetMapping("/jwks.json")
    public ResponseEntity<Map<String, Object>> jwks() {
        return ResponseEntity.ok(jwksService.getJwks());
    }
}
