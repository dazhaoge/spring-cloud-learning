package com.learning.cloud;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 本地教学用 HS256 JWT。生产系统建议使用独立认证服务和密钥管理。
 */
@Service
public class JwtService {
    private final byte[] secret;
    private final ObjectMapper mapper;

    public JwtService(@Value("${app.jwt.secret:local-learning-only-change-this-secret}") String secret, ObjectMapper mapper) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.mapper = mapper;
    }

    public String issue(String username) {
        try {
            String header = encode(mapper.writeValueAsBytes(Map.of("alg", "HS256", "typ", "JWT")));
            long now = Instant.now().getEpochSecond();
            String payload = encode(mapper.writeValueAsBytes(Map.of("sub", username, "iat", now, "exp", now + 3600)));
            String signed = header + "." + payload;
            return signed + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(sign(signed));
        } catch (Exception exception) {
            throw new IllegalStateException("无法签发访问令牌", exception);
        }
    }

    public String subject(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) return null;
            var header = mapper.readTree(Base64.getUrlDecoder().decode(parts[0]));
            if (!"HS256".equals(header.path("alg").asText())) return null;
            byte[] supplied = Base64.getUrlDecoder().decode(parts[2]);
            if (!MessageDigest.isEqual(sign(parts[0] + "." + parts[1]), supplied)) return null;
            var payload = mapper.readTree(Base64.getUrlDecoder().decode(parts[1]));
            if (payload.path("exp").asLong(0) <= Instant.now().getEpochSecond()) return null;
            String username = payload.path("sub").asText("");
            return username.isBlank() ? null : username;
        } catch (Exception exception) {
            return null;
        }
    }

    /** Returns the signed token expiry; callers first authenticate the token with subject(). */
    public Instant expiresAt(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) return Instant.EPOCH;
            var payload = mapper.readTree(Base64.getUrlDecoder().decode(parts[1]));
            long expiresAt = payload.path("exp").asLong(0);
            return expiresAt <= 0 ? Instant.EPOCH : Instant.ofEpochSecond(expiresAt);
        } catch (Exception exception) {
            return Instant.EPOCH;
        }
    }

    /** Store only a one-way digest in the revocation table, never the bearer token itself. */
    public String fingerprint(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (Exception exception) {
            throw new IllegalStateException("无法计算令牌摘要", exception);
        }
    }

    private String encode(byte[] value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private byte[] sign(String value) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret, "HmacSHA256"));
        return mac.doFinal(value.getBytes(StandardCharsets.US_ASCII));
    }
}
