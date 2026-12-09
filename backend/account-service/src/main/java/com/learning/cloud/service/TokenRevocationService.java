package com.learning.cloud.service;

import com.learning.cloud.JwtService;
import com.learning.cloud.mapper.RevokedTokenMapper;
import java.sql.Timestamp;
import java.time.Instant;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Durable JWT revocation for the current account service; only a SHA-256 fingerprint is stored. */
@Service
public class TokenRevocationService {
  private final JwtService jwt;
  private final RevokedTokenMapper revokedTokens;

  public TokenRevocationService(JwtService jwt, RevokedTokenMapper revokedTokens) {
    this.jwt = jwt;
    this.revokedTokens = revokedTokens;
  }

  public boolean isRevoked(String token) {
    return isFingerprintRevoked(jwt.fingerprint(token));
  }

  public boolean isFingerprintRevoked(String fingerprint) {
    return revokedTokens.countActive(fingerprint) > 0;
  }

  public void revoke(String token) {
    Instant expiresAt = jwt.expiresAt(token);
    if (!expiresAt.isAfter(Instant.now())) return;
    revokedTokens.revoke(jwt.fingerprint(token), Timestamp.from(expiresAt));
  }

  /** Expired JWTs are invalid even without a row; remove their hashes to bound table growth. */
  @Scheduled(cron = "0 17 * * * *")
  public void purgeExpired() {
    revokedTokens.deleteExpired();
  }
}
