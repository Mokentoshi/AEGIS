package dev.aegis;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("!worker")
@RequestMapping("/api/organizations")
class Organizations {
  final JdbcTemplate db;
  final Identity identity;
  final Events events;

  Organizations(JdbcTemplate db, Identity identity, Events events) {
    this.db = db;
    this.identity = identity;
    this.events = events;
  }

  record Organization(
      @NotBlank @Size(max = 60) String name,
      @NotNull @Pattern(regexp = "[a-zA-Z0-9_-]{3,48}") String login,
      @NotNull @Size(min = 12, max = 60) String password) {}

  @GetMapping
  Object list(Principal p) {
    identity.actor(p).require();
    return db.queryForList("select id,name from tenants order by name");
  }

  @PostMapping
  @Transactional
  public void create(Principal p, @Valid @RequestBody Organization org) {
    var actor = identity.actor(p);
    actor.require();
    String id = UUID.randomUUID().toString();
    if (db.update("insert into tenants values(?,?) on conflict do nothing", id, org.name) == 0)
      throw Book.conflict("Organization already exists");
    if (db.update(
            "insert into members(login,tenant,role,password_hash) values(?,?,'ADMINISTRATOR',?) on"
                + " conflict do nothing",
            org.login,
            id,
            new BCryptPasswordEncoder().encode(org.password))
        == 0) throw Book.conflict("Login already exists");
    for (var rule : Risk.defaults())
      db.update("insert into rules values(?,?,?)", id, rule.name(), rule.weight());
    events.emit(actor, id, "OrganizationCreated", org.name);
    events.emit(
        new Actor(id, "system", "SUPER_ADMIN"), org.login, "AdministratorCreated", org.name);
  }
}
