package com.example.demo.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.demo.user.User;
import com.example.demo.user.UserRepository;

import jakarta.persistence.EntityManager;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@TestPropertySource(properties = {
    "spring.flyway.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
class RefreshTokenRepositoryTest {

  @Autowired
  private RefreshTokenRepository refreshTokenRepository;

  @Autowired
  private UserRepository userRepository;

  // A java bean used for managing transaction without @Transactional
  @Autowired
  private TransactionTemplate transactionTemplate;

  @Autowired
  private EntityManager entityManager;

  private RefreshToken saveToken(String username, String tokenHash, Instant expiresAt, boolean revoked) {
    User user = userRepository.save(new User(username, User.Role.STUDENT, User.Status.ACTIVE, "hashed-pw"));
    RefreshToken token = new RefreshToken(user, tokenHash, expiresAt);
    token.setRevoked(revoked);
    // saveAndFlush() instead of save() here because we need to
    return refreshTokenRepository.saveAndFlush(token);
  }

  @Test
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void sendsTwoRevokeRequests_OnlyTheFirstRequestIsSuccessed() {
    Instant expiresAt = Instant.now().plus(Duration.ofDays(7));

    RefreshToken saved = transactionTemplate
        .execute(status -> saveToken("Klein", "verystrongpassword", expiresAt, false));

    // An abstract layer managing thread and process pool -> use it to create two
    // thread
    ExecutorService executor = Executors.newFixedThreadPool(2);

    try {
      // Create a countDown with a value of 2,
      CountDownLatch ready = new CountDownLatch(2);
      CountDownLatch start = new CountDownLatch(1);

      // Callable is used to returns the result from two threads -> for conventience
      // Read concurrent-logout.md in docs for more details

      Callable<Integer> task = () -> {
        ready.countDown();
        start.await();
        return transactionTemplate
            .execute(status -> refreshTokenRepository.revokeIfActive(saved.getTokenHash(), Instant.now()));
      };
      Future<Integer> f1 = executor.submit(task);
      Future<Integer> f2 = executor.submit(task);

      ready.await(); // main waits for BOTH workers to call ready.countDown() (2 -> 1 -> 0)
      start.countDown(); // main calls start.countDown() (1 -> 0) -> wakes up BOTH workers!

      // 5 here means maximum timeout not waits for 5 seconds
      int status1 = f1.get(5, TimeUnit.SECONDS);
      int status2 = f2.get(5, TimeUnit.SECONDS);

      int[] status = { status1, status2 };
      boolean pass = Arrays.equals(status, new int[] { 0, 1 })
          || Arrays.equals(status, new int[] { 1, 0 });

      assertTrue(pass); // instead of assertEquals(true, pass)
      assertTrue(refreshTokenRepository.findById(saved.getId()).orElseThrow().isRevoked());
    } catch (InterruptedException e) {
      // await() / get() throwing this clears the thread's interrupt flag, so restore
      // it
      Thread.currentThread().interrupt();
      fail("Test interrupted while waiting for the worker threads", e);
    } catch (ExecutionException | TimeoutException e) {
      // a worker thread itself failed (e.g. interrupted at start.await()), or took
      // too long
      fail("Worker thread failed or timed out", e);
    } finally {
      executor.shutdownNow(); // always release the pool, even on failure/interrupt
      transactionTemplate.executeWithoutResult(status -> {
        refreshTokenRepository.deleteById(saved.getId());
        userRepository.deleteById(saved.getUser().getId());
      });
    }
  }

  @Test
  void revokeIfActive_whenAlreadyRevoked_returnsZero() {
    Instant now = Instant.now();
    RefreshToken saved = saveToken("already-revoked-user", "hash-already-revoked", now.plus(Duration.ofDays(7)), true);

    int updated = refreshTokenRepository.revokeIfActive(saved.getTokenHash(), now);
    entityManager.clear();

    assertEquals(0, updated);
    assertTrue(refreshTokenRepository.findById(saved.getId()).orElseThrow().isRevoked());
  }

  @Test
  void revokeIfActive_whenExpired_returnsZeroAndLeavesRevokedFalse() {
    Instant now = Instant.now();
    RefreshToken saved = saveToken("expired-user", "hash-expired", now.minusSeconds(1), false);

    int updated = refreshTokenRepository.revokeIfActive(saved.getTokenHash(), now);
    entityManager.clear();

    assertEquals(0, updated);
    assertFalse(refreshTokenRepository.findById(saved.getId()).orElseThrow().isRevoked());
  }

  @Test
  void revokeIfActive_whenExpiresAtEqualsNow_returnsZeroAndLeavesRevokedFalse() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    RefreshToken saved = saveToken("boundary-user", "hash-boundary", now, false);

    int updated = refreshTokenRepository.revokeIfActive(saved.getTokenHash(), now);
    entityManager.clear();

    assertEquals(0, updated);
    assertFalse(refreshTokenRepository.findById(saved.getId()).orElseThrow().isRevoked());
  }

  @Test
  void revokeIfActive_whenUnknownTokenHash_returnsZero() {
    int updated = refreshTokenRepository.revokeIfActive("unknown-hash", Instant.now());

    assertEquals(0, updated);
  }

  @Test
  void revokeIfActive_onlyRevokesMatchingToken() {
    Instant now = Instant.now();
    RefreshToken tokenA = saveToken("user-a", "hash-a", now.plus(Duration.ofDays(7)), false);
    RefreshToken tokenB = saveToken("user-b", "hash-b", now.plus(Duration.ofDays(7)), false);

    int updated = refreshTokenRepository.revokeIfActive(tokenA.getTokenHash(), now);
    entityManager.clear();

    assertEquals(1, updated);
    assertTrue(refreshTokenRepository.findById(tokenA.getId()).orElseThrow().isRevoked());
    assertFalse(refreshTokenRepository.findById(tokenB.getId()).orElseThrow().isRevoked());
  }

  @Test
  void findByTokenHash_whenPresent_returnsMatchingToken() {
    Instant expiresAt = Instant.now().plus(Duration.ofDays(7));
    RefreshToken saved = saveToken("find-user", "hash-find-me", expiresAt, false);

    Optional<RefreshToken> found = refreshTokenRepository.findByTokenHash("hash-find-me");

    assertTrue(found.isPresent());
    assertEquals(saved.getId(), found.get().getId());
    assertEquals("hash-find-me", found.get().getTokenHash());
  }

  @Test
  void findByTokenHash_whenAbsent_returnsEmpty() {
    Optional<RefreshToken> found = refreshTokenRepository.findByTokenHash("does-not-exist");

    assertTrue(found.isEmpty());
  }

  @Test
  void saveAndFlush_whenDuplicateTokenHash_throwsDataIntegrityViolationException() {
    Instant expiresAt = Instant.now().plus(Duration.ofDays(7));
    saveToken("dup-user-1", "duplicate-hash", expiresAt, false);

    assertThrows(
        DataIntegrityViolationException.class,
        () -> saveToken("dup-user-2", "duplicate-hash", expiresAt, false));
  }

}
