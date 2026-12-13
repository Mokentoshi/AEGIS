package dev.aegis;

import org.springframework.security.access.AccessDeniedException;

record Actor(String tenant, String login, String role) {
  void require(String... roles) {
    if (!role.equals("SUPER_ADMIN") && !java.util.List.of(roles).contains(role))
      throw new AccessDeniedException("Forbidden");
  }
}
