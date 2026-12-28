package com.example.demo.auth;

import java.time.Duration;
import java.util.Optional;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.example.demo.user.CustomUserPrincipal;
import com.example.demo.user.User;

import jakarta.servlet.http.HttpServletResponse;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

  private final AuthenticationManager authenticationManager;
  private final JwtService jwtService;
  private final RefreshTokenService refreshTokenService;

  public AuthController(AuthenticationManager authenticationManager, JwtService jwtService,
      RefreshTokenService refreshTokenService) {
    this.authenticationManager = authenticationManager;
    this.jwtService = jwtService;
    this.refreshTokenService = refreshTokenService;
  }

  @PostMapping("/login")
  public LoginResponse login(@RequestBody LoginRequest request, HttpServletResponse response) {
    Authentication authentication = authenticationManager.authenticate(
        new UsernamePasswordAuthenticationToken(
            request.username(),
            request.password()));

    CustomUserPrincipal principal = (CustomUserPrincipal) authentication.getPrincipal();
    String accessToken = jwtService.generateAccessToken(principal);

    String rawToken = refreshTokenService.createRefreshToken(principal.getId());

    // • Strict — send the cookie only for requests within myapp.com. Strongest
    // restriction; links from another site may
    // open your app without the cookie on that first request.
    //
    // • Lax — usually send it for normal, top-level navigation to your app, such as
    // clicking a link. Don’t send it for
    // many background or form requests started by another site. This is a common
    // default.
    //
    // • None — allow the cookie on cross-site requests too. Browsers require Secure
    // with this, so it needs HTTPS.

    ResponseCookie cookie = buildRefreshCookie(rawToken, Duration.ofDays(7));

    // 1. Server sends Set-Cookie in the login response.
    // 2. Browser stores the cookie.
    // 3. On a later matching request, browser sends it back in a Cookie header.
    // 4. Spring reads it with @CookieValue.

    response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());

    return new LoginResponse(accessToken);
  }

  // ResponseEntity is Spring's wrapper representing a whole HTTP response
  // includes status code, header (Set-Cookie, Location), body
  @PostMapping("/refresh")
  public ResponseEntity<LoginResponse> refresh(
      @CookieValue(name = "refresh_token", required = false) String rawToken) {
    if (rawToken == null || rawToken.isBlank()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    Optional<RefreshToken> refreshTokenOpt = refreshTokenService.findValidToken(rawToken);
    if (refreshTokenOpt.isEmpty()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    RefreshToken refreshToken = refreshTokenOpt.get();
    User user = refreshToken.getUser();
    if (user.getStatus() != User.Status.ACTIVE) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    String accessToken = jwtService.generateAccessToken(new CustomUserPrincipal(user));

    return ResponseEntity.ok(new LoginResponse(accessToken));
  }

  @PostMapping("/logout")
  public ResponseEntity<Void> logout(
      @CookieValue(name = "refresh_token", required = false) String rawToken) {
    if (rawToken != null && !rawToken.isBlank()) {
      refreshTokenService.revokeRefreshToken(rawToken);
    }

    ResponseCookie clearCookie = buildRefreshCookie("", Duration.ZERO); // must match the login cookie's path
    // This line commands browser to clean storedCookie
    return ResponseEntity.noContent()
        .header(HttpHeaders.SET_COOKIE, clearCookie.toString())
        .build();
  }

  private ResponseCookie buildRefreshCookie(String value, Duration maxAge) {
    return ResponseCookie.from("refresh_token", value)
        .httpOnly(true) // Prevents JavaScript from reading cookie, without it, refresh token may be
                        // easier to exploit
        .secure(true) // false only for local http://dev if needed -> Tells the browser to send the
                      // request through HTTP as well as HTTPS if the value is false -> true = HTTPS
                      // only -> However, most browsers consider localhost as trusthworthy so it may
                      // work well on local dev with zero extra setup
        .sameSite("Lax") // or "Strict"
        .path("/api/auth") // Limits reqests receiving cookie to /api/auth
        .maxAge(maxAge)
        .build();
  }

  public record LoginRequest(
      String username,
      String password) {
  }

  public record LoginResponse(
      String accessToken) {
  }
}
