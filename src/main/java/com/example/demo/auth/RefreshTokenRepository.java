package com.example.demo.auth;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
  Optional<RefreshToken> findByTokenHash(String tokenHash);

  // This query returns 1 if succeeded and 0 if failed. Why? It handle both or
  // many requests on one token at the same time. If the previous request is
  // succeeded and the second request comes -> it will returns 0 means fail,
  // instead of running update on database
  @Modifying
  @Query("""
      update RefreshToken token
      set token.revoked = true
      where token.tokenHash = :tokenHash
        and token.revoked = false
        and token.expiresAt > :now
      """)
  int revokeIfActive(
      @Param("tokenHash") String tokenHash,
      @Param("now") Instant now);
}
