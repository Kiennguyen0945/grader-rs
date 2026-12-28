package com.example.demo.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.demo.user.User;
import com.example.demo.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private RefreshTokenService refreshTokenService;

    private static String sha256Hex(String rawToken) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hashBytes = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(hashBytes);
    }

    private static User sampleUser() {
        return new User("alice", User.Role.STUDENT, User.Status.ACTIVE, "hashed-pw");
    }

    @Test
    void createRefreshToken_savesHashedTokenAndReturnsRawUrlSafeToken() throws Exception {
        Long userId = 1L;
        User user = sampleUser();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        Instant before = Instant.now();

        String rawToken = refreshTokenService.createRefreshToken(userId);

        Instant after = Instant.now();

        assertNotNull(rawToken);
        assertEquals(43, rawToken.length()); // 32 bytes in unpadded Base64url
        assertFalse(rawToken.contains("+"));
        assertFalse(rawToken.contains("/"));
        assertFalse(rawToken.contains("="));
        assertEquals(32, Base64.getUrlDecoder().decode(rawToken).length);

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(captor.capture());

        RefreshToken saved = captor.getValue();
        assertEquals(user, saved.getUser());
        assertEquals(sha256Hex(rawToken), saved.getTokenHash());
        assertNotEquals(rawToken, saved.getTokenHash());
        assertFalse(saved.isRevoked());
        assertFalse(saved.getExpiresAt().isBefore(before.plus(Duration.ofDays(7))));
        assertFalse(saved.getExpiresAt().isAfter(after.plus(Duration.ofDays(7))));
    }

    @Test
    void createRefreshToken_generatesUniqueTokens() {
        Long userId = 1L;
        User user = sampleUser();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        String first = refreshTokenService.createRefreshToken(userId);
        String second = refreshTokenService.createRefreshToken(userId);

        assertNotEquals(first, second);
    }

    @Test
    void createRefreshToken_whenUserNotFound_throwsIllegalArgumentException() {
        Long userId = 999L;
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> refreshTokenService.createRefreshToken(userId));
        verifyNoInteractions(refreshTokenRepository);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " ", "\t\n" })
    void findValidToken_whenNullOrBlank_returnsEmptyWithoutQueryingRepository(String rawToken) {
        Optional<RefreshToken> result = refreshTokenService.findValidToken(rawToken);

        assertTrue(result.isEmpty());
        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void findValidToken_whenActiveAndNotExpired_returnsToken() throws Exception {
        String rawToken = "valid-raw-token";
        String expectedHash = sha256Hex(rawToken);
        RefreshToken active = new RefreshToken(sampleUser(), expectedHash, Instant.now().plus(Duration.ofMinutes(30)));
        when(refreshTokenRepository.findByTokenHash(expectedHash)).thenReturn(Optional.of(active));

        Optional<RefreshToken> result = refreshTokenService.findValidToken(rawToken);

        assertTrue(result.isPresent());
        assertEquals(active, result.get());
        verify(refreshTokenRepository).findByTokenHash(expectedHash);
    }

    @Test
    void findValidToken_whenNotFound_returnsEmpty() throws Exception {
        String rawToken = "missing-token";
        String expectedHash = sha256Hex(rawToken);
        when(refreshTokenRepository.findByTokenHash(expectedHash)).thenReturn(Optional.empty());

        Optional<RefreshToken> result = refreshTokenService.findValidToken(rawToken);

        assertTrue(result.isEmpty());
    }

    @Test
    void findValidToken_whenRevoked_returnsEmpty() throws Exception {
        String rawToken = "revoked-token";
        String expectedHash = sha256Hex(rawToken);
        RefreshToken revoked = new RefreshToken(sampleUser(), expectedHash, Instant.now().plus(Duration.ofMinutes(30)));
        revoked.setRevoked(true);
        when(refreshTokenRepository.findByTokenHash(expectedHash)).thenReturn(Optional.of(revoked));

        Optional<RefreshToken> result = refreshTokenService.findValidToken(rawToken);

        assertTrue(result.isEmpty());
    }

    @Test
    void findValidToken_whenExpired_returnsEmpty() throws Exception {
        String rawToken = "expired-token";
        String expectedHash = sha256Hex(rawToken);
        RefreshToken expired = new RefreshToken(sampleUser(), expectedHash, Instant.now().minusSeconds(1));
        when(refreshTokenRepository.findByTokenHash(expectedHash)).thenReturn(Optional.of(expired));

        Optional<RefreshToken> result = refreshTokenService.findValidToken(rawToken);

        assertTrue(result.isEmpty());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " ", "\t\n" })
    void revokeRefreshToken_whenNullOrBlank_returnsFalseWithoutQueryingRepository(String rawToken) {
        boolean result = refreshTokenService.revokeRefreshToken(rawToken);

        assertFalse(result);
        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void revokeRefreshToken_whenActiveTokenRevoked_returnsTrue() throws Exception {
        String rawToken = "active-token";
        String expectedHash = sha256Hex(rawToken);
        when(refreshTokenRepository.revokeIfActive(eq(expectedHash), any(Instant.class))).thenReturn(1);

        boolean result = refreshTokenService.revokeRefreshToken(rawToken);

        assertTrue(result);
        ArgumentCaptor<Instant> nowCaptor = ArgumentCaptor.forClass(Instant.class);
        verify(refreshTokenRepository).revokeIfActive(eq(expectedHash), nowCaptor.capture());
        assertNotNull(nowCaptor.getValue());
    }

    @Test
    void revokeRefreshToken_whenNoRowUpdated_returnsFalse() throws Exception {
        String rawToken = "inactive-or-missing-token";
        String expectedHash = sha256Hex(rawToken);
        when(refreshTokenRepository.revokeIfActive(eq(expectedHash), any(Instant.class))).thenReturn(0);

        boolean result = refreshTokenService.revokeRefreshToken(rawToken);

        assertFalse(result);
        verify(refreshTokenRepository).revokeIfActive(eq(expectedHash), any(Instant.class));
    }
}
