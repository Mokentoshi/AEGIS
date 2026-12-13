package dev.aegis;

import java.security.Principal;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.*;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@Configuration
class Security {
  @Bean
  @ConditionalOnProperty(name = "OIDC_ISSUER")
  ClientRegistrationRepository registrations(
      @Value("${OIDC_ISSUER}") String issuer,
      @Value("${WEB_ORIGIN:http://127.0.0.1:3000}") String web) {
    var registration =
        ClientRegistrations.fromIssuerLocation(issuer)
            .registrationId("keycloak")
            .clientId("aegis")
            .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
            .scope("openid", "profile", "email")
            .redirectUri(web + "/api/login/oauth2/code/keycloak")
            .build();
    return new InMemoryClientRegistrationRepository(registration);
  }

  @Bean
  UserDetailsService users(JdbcTemplate db) {
    return name ->
        db
            .query(
                "select * from members where login=? and enabled and password_hash is not null",
                (r, n) ->
                    User.withUsername(name)
                        .password("{bcrypt}" + r.getString("password_hash"))
                        .roles(r.getString("role"))
                        .build(),
                name)
            .stream()
            .findFirst()
            .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
  }

  @Bean
  SecurityFilterChain chain(
      HttpSecurity http,
      Identity identity,
      @Value("${OIDC_ISSUER:}") String issuer,
      @Value("${WEB_ORIGIN:http://127.0.0.1:3000}") String web)
      throws Exception {
    http.authorizeHttpRequests(
            a ->
                a.requestMatchers(
                        "/api/token",
                        "/api/login",
                        "/actuator/health",
                        "/actuator/prometheus",
                        "/error")
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        .exceptionHandling(e -> e.authenticationEntryPoint((req, res, x) -> res.sendError(401)))
        .headers(
            h ->
                h.contentSecurityPolicy(
                    c ->
                        c.policyDirectives(
                            "default-src 'self'; style-src 'self' 'unsafe-inline'; frame-ancestors"
                                + " 'none'")))
        .formLogin(
            f ->
                f.loginProcessingUrl("/api/login")
                    .successHandler(
                        (req, res, a) -> {
                          identity.log(a, "Login");
                          res.setStatus(204);
                        })
                    .failureHandler((req, res, e) -> res.sendError(401)))
        .logout(
            l ->
                l.logoutUrl("/api/logout")
                    .logoutSuccessHandler(
                        (req, res, a) -> {
                          if (a != null) identity.log(a, "Logout");
                          res.setStatus(204);
                        }));
    if (!issuer.isBlank()) {
      http.oauth2Login(
          o ->
              o.authorizationEndpoint(a -> a.baseUri("/api/oauth2/authorization"))
                  .redirectionEndpoint(r -> r.baseUri("/api/login/oauth2/code/*"))
                  .successHandler(
                      (req, res, a) -> {
                        identity.log(a, "OidcLogin");
                        res.sendRedirect(web + "/");
                      })
                  .failureHandler((req, res, e) -> res.sendError(401)));
      var decoder =
          org.springframework.security.oauth2.jwt.JwtDecoders
              .<org.springframework.security.oauth2.jwt.NimbusJwtDecoder>fromIssuerLocation(issuer);
      decoder.setJwtValidator(
          new org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator<>(
              org.springframework.security.oauth2.jwt.JwtValidators.createDefaultWithIssuer(issuer),
              new org.springframework.security.oauth2.jwt.JwtClaimValidator<java.util.List<String>>(
                  "aud", v -> v != null && v.contains("aegis"))));
      http.oauth2ResourceServer(o -> o.jwt(j -> j.decoder(decoder)));
    }
    return http.build();
  }
}

@RestController
class TokenApi {
  @GetMapping("/api/token")
  Map<String, String> token(CsrfToken csrf, @Value("${OIDC_ISSUER:}") String issuer) {
    return Map.of("token", csrf.getToken(), "issuer", issuer);
  }
}

@Service
class Identity {
  final JdbcTemplate db;
  final Events events;

  Identity(JdbcTemplate db, Events events) {
    this.db = db;
    this.events = events;
  }

  Actor actor(Principal principal) {
    boolean federated =
        principal instanceof JwtAuthenticationToken
            || principal instanceof OAuth2AuthenticationToken;
    return db
        .query(
            "select tenant,login,role from members where "
                + (federated ? "subject" : "login")
                + "=? and enabled",
            (r, n) -> new Actor(r.getString(1), r.getString(2), r.getString(3)),
            principal.getName())
        .stream()
        .findFirst()
        .orElseThrow(
            () -> new org.springframework.security.access.AccessDeniedException("Access revoked"));
  }

  @Transactional
  public void log(Principal p, String kind) {
    var a = actor(p);
    events.emit(a, a.login(), kind, "");
  }
}
