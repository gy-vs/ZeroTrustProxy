package com.zerotrust.auth.service;

import com.zerotrust.auth.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TokenService {

    private final JwksService jwksService;

    @Value("${jwt.access-token-expiration:3600}")
    private long accessTokenExpiration;

    @Value("${jwt.refresh-token-expiration:604800}")
    private long refreshTokenExpiration;

    @Value("${jwt.issuer:zerotrust-auth-center}")
    private String issuer;

    public String generateAccessToken(User user, boolean mfaDone) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("preferred_username", user.getUsername());
        claims.put("email", user.getEmail());
        claims.put("groups", user.getGroups().stream()
                .map(g -> g.getName())
                .collect(Collectors.toList()));
        claims.put("mfa_done", mfaDone);

        return Jwts.builder()
                .header().keyId(jwksService.getKeyId()).and()
                .claims(claims)
                .subject(user.getId().toString())
                .issuer(issuer)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + accessTokenExpiration * 1000))
                .signWith(getSigningKey())
                .compact();
    }

    public String generateRefreshToken(User user) {
        return Jwts.builder()
                .header().keyId(jwksService.getKeyId()).and()
                .subject(user.getId().toString())
                .claim("type", "refresh")
                .issuer(issuer)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + refreshTokenExpiration * 1000))
                .signWith(getSigningKey())
                .compact();
    }

    public String generateIdToken(User user, String nonce) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("preferred_username", user.getUsername());
        claims.put("email", user.getEmail());
        if (nonce != null) {
            claims.put("nonce", nonce);
        }

        return Jwts.builder()
                .header().keyId(jwksService.getKeyId()).and()
                .claims(claims)
                .subject(user.getId().toString())
                .issuer(issuer)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + accessTokenExpiration * 1000))
                .signWith(getSigningKey())
                .compact();
    }

    public Long getUserIdFromRefreshToken(String refreshToken) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(getVerifyKey())
                    .build()
                    .parseSignedClaims(refreshToken)
                    .getPayload();
            
            String subject = claims.getSubject();
            return Long.parseLong(subject);
        } catch (Exception e) {
            log.error("Failed to parse refresh token: {}", e.getMessage());
            return null;
        }
    }

    public Claims parseToken(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(getVerifyKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (Exception e) {
            log.error("Failed to parse token: {}", e.getMessage());
            return null;
        }
    }

    private PrivateKey getSigningKey() {
        return jwksService.getKeyPair().getPrivate();
    }

    private PublicKey getVerifyKey() {
        return jwksService.getKeyPair().getPublic();
    }
}
