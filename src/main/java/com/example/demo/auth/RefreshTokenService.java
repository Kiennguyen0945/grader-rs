package com.example.demo.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import org.springframework.stereotype.Service;

import com.example.demo.user.User;
import com.example.demo.user.UserRepository;

@Service
public class RefreshTokenService {
  private final SecureRandom secureRandom = new SecureRandom();
  private final RefreshTokenRepository refreshTokenRepository;
  private final UserRepository userRepository;

  public RefreshTokenService(RefreshTokenRepository refreshTokenRepository, UserRepository userRepository) {
    this.refreshTokenRepository = refreshTokenRepository;
    this.userRepository = userRepository;
  }

  public String createRefreshToken(Long userId) {
    User user = userRepository.findById(userId)
        .orElseThrow(() -> new IllegalArgumentException(
            "User not found: " + userId));

    byte[] bytes = new byte[32];
    secureRandom.nextBytes(bytes);
    // UrlEncoder -> without it the token may contain special characters which may
    // not be proceeded normaly on a URL
    // withoutPadding -> Base64 may add = at the end of the token. Using it if you
    // want your token a little bit shorter
    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

    Instant expiresAt = Instant.now().plus(Duration.ofDays(7));

    String tokenHash = hashToken(token);

    RefreshToken refreshToken = new RefreshToken(user, tokenHash, expiresAt);

    refreshTokenRepository.save(refreshToken);

    return token;
  }

  public Optional<RefreshToken> findValidToken(String rawToken) {
    if (rawToken == null || rawToken.isBlank()) {
      return Optional.empty();
    }

    String tokenHash = hashToken(rawToken);

    return refreshTokenRepository.findByTokenHash(tokenHash)
        // Keeps the token only if the condition is true;
        .filter(token -> !token.isRevoked())
        .filter(token -> Instant.now().isBefore(token.getExpiresAt()));
    // returns true if the token isn't empty. and false if the token is empty ->
    // .isPresent()
  }

  private String hashToken(String rawToken) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      byte[] hashBytes = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(hashBytes);
    } catch (java.security.NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is unavailable", e);
    }
  }

  // We don't use setRevoked(true) and save directly instead because we may need
  // to handle both incoming request for only one token at the same time
  // The solution is that we need to make a database transaction like
  // revokeIfActive in RefreshTokenRepository
  // We need a transactional for an update fucntion -> it prevents "no
  // transaction" and provides safe rollback and a couple of other things
  @Transactional
  public boolean revokeRefreshToken(String rawToken) {
    if (rawToken == null || rawToken.isBlank()) {
      return false;
    }

    Instant now = Instant.now();
    String tokenHash = hashToken(rawToken);

    int i = refreshTokenRepository.revokeIfActive(tokenHash, now);

    if (i == 1) {
      return true;
    } else {
      return false;
    }
  }

}
