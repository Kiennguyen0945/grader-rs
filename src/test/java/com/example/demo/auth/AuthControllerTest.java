package com.example.demo.auth;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.example.demo.user.CustomUserPrincipal;
import com.example.demo.user.User;

import jakarta.servlet.http.Cookie;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

  private MockMvc mockMvc;

  @Mock
  private AuthenticationManager authenticationManager;

  @Mock
  private JwtService jwtService;

  @Mock
  private RefreshTokenService refreshTokenService;

  @InjectMocks
  private AuthController authController;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.standaloneSetup(authController).build();
  }

  private static User sampleUser(User.Status status) {
    return new User("alice", User.Role.STUDENT, status, "hashed-pw");
  }

  @Test
  void login_returnsAccessTokenAndSetsRefreshCookie() throws Exception {
    User user = sampleUser(User.Status.ACTIVE);
    CustomUserPrincipal principal = new CustomUserPrincipal(user);
    Authentication authentication = mock(Authentication.class);

    when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
        .thenReturn(authentication);
    when(authentication.getPrincipal()).thenReturn(principal);
    when(jwtService.generateAccessToken(principal)).thenReturn("jwt-access-token");
    when(refreshTokenService.createRefreshToken(principal.getId())).thenReturn("raw-refresh-token");

    mockMvc.perform(post("/api/auth/login")
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {"username":"alice","password":"secret"}
            """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").value("jwt-access-token"))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("refresh_token=raw-refresh-token")))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Secure")))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=Lax")))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Path=/api/auth")));
  }

  @Test
  void refresh_whenCookieMissing_returnsUnauthorized() throws Exception {
    mockMvc.perform(post("/api/auth/refresh"))
        .andExpect(status().isUnauthorized());

    verifyNoInteractions(refreshTokenService, jwtService);
  }

  @ParameterizedTest
  @ValueSource(strings = { "", " " })
  void refresh_whenCookieBlank_returnsUnauthorized(String blankToken) throws Exception {
    mockMvc.perform(post("/api/auth/refresh")
        .cookie(new Cookie("refresh_token", blankToken)))
        .andExpect(status().isUnauthorized());

    verifyNoInteractions(refreshTokenService, jwtService);
  }

  @Test
  void refresh_whenTokenInvalid_returnsUnauthorized() throws Exception {
    when(refreshTokenService.findValidToken("invalid-token")).thenReturn(Optional.empty());

    mockMvc.perform(post("/api/auth/refresh")
        .cookie(new Cookie("refresh_token", "invalid-token")))
        .andExpect(status().isUnauthorized());

    verifyNoInteractions(jwtService);
  }

  @Test
  void refresh_whenUserInactive_returnsUnauthorized() throws Exception {
    User inactiveUser = sampleUser(User.Status.LOCKED);
    RefreshToken token = new RefreshToken(inactiveUser, "hashed", Instant.now().plus(Duration.ofDays(1)));
    when(refreshTokenService.findValidToken("valid-token")).thenReturn(Optional.of(token));

    mockMvc.perform(post("/api/auth/refresh")
        .cookie(new Cookie("refresh_token", "valid-token")))
        .andExpect(status().isUnauthorized());

    verifyNoInteractions(jwtService);
  }

  @Test
  void refresh_whenValidTokenAndActiveUser_returnsNewAccessToken() throws Exception {
    User activeUser = sampleUser(User.Status.ACTIVE);
    RefreshToken token = new RefreshToken(activeUser, "hashed", Instant.now().plus(Duration.ofDays(1)));
    when(refreshTokenService.findValidToken("valid-token")).thenReturn(Optional.of(token));
    when(jwtService.generateAccessToken(any(CustomUserPrincipal.class))).thenReturn("new-access-token");

    mockMvc.perform(post("/api/auth/refresh")
        .cookie(new Cookie("refresh_token", "valid-token")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").value("new-access-token"));
  }

  @Test
  void logout_whenCookiePresent_revokesTokenAndClearsCookie() throws Exception {
    mockMvc.perform(post("/api/auth/logout")
        .cookie(new Cookie("refresh_token", "raw-refresh-token")))
        .andExpect(status().isNoContent())
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("refresh_token=")))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Secure")))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=Lax")))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Path=/api/auth")));

    verify(refreshTokenService).revokeRefreshToken("raw-refresh-token");
  }

  @Test
  void logout_whenCookieMissing_stillClearsCookieAndReturnsNoContent() throws Exception {
    mockMvc.perform(post("/api/auth/logout"))
        .andExpect(status().isNoContent())
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("refresh_token=")))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Path=/api/auth")));

    verify(refreshTokenService, never()).revokeRefreshToken(any());
  }
}
