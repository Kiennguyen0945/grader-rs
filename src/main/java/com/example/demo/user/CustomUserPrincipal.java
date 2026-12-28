package com.example.demo.user;

import org.springframework.security.core.userdetails.UserDetails;
import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

public class CustomUserPrincipal
    implements UserDetails {

  private final Long id;
  private final String username;
  private final String password;
  private final Collection<? extends GrantedAuthority> authorities;
  private final boolean enabled;

  public CustomUserPrincipal(
      Long id,
      String username,
      String password,
      Collection<? extends GrantedAuthority> authorities,
      boolean enabled) {
    this.id = id;
    this.username = username;
    this.password = password;
    this.authorities = authorities;
    this.enabled = enabled;
  }

  public CustomUserPrincipal(User user) {
    this(
        user.getId(),
        user.getUsername(),
        user.getPasswordHash(),
        List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())),
        user.getStatus() == User.Status.ACTIVE);
  }

  public Long getId() {
    return id;
  }

  /**
   * True when this principal carries the given application role (e.g. LECTURER).
   */
  public boolean hasRole(User.Role role) {
    String authority = "ROLE_" + role.name();
    return authorities.stream().anyMatch(a -> a.getAuthority().equals(authority));
  }

  @Override
  public String getUsername() {
    return username;
  }

  @Override
  public String getPassword() {
    return password;
  }

  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return authorities;
  }

  @Override
  public boolean isEnabled() {
    return enabled;
  }

  @Override
  public boolean isAccountNonExpired() {
    return true;
  }

  @Override
  public boolean isAccountNonLocked() {
    return true;
  }

  @Override
  public boolean isCredentialsNonExpired() {
    return true;
  }
}
