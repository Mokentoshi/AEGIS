package dev.aegis;

import jakarta.servlet.http.HttpSession;
import java.security.Principal;
import java.util.concurrent.*;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@Profile("!worker")
class StreamApi {
  record Subscriber(Actor actor, HttpSession session) {}

  final ConcurrentMap<SseEmitter, Subscriber> streams = new ConcurrentHashMap<>();
  final JdbcTemplate db;
  final Identity identity;

  StreamApi(JdbcTemplate db, Identity identity) {
    this.db = db;
    this.identity = identity;
  }

  @GetMapping(value = "/api/stream", produces = "text/event-stream")
  SseEmitter stream(Principal principal, HttpSession session) {
    var actor = identity.actor(principal);
    var emitter = new SseEmitter(180000L);
    streams.put(emitter, new Subscriber(actor, session));
    emitter.onCompletion(() -> streams.remove(emitter));
    emitter.onTimeout(emitter::complete);
    return emitter;
  }

  @Scheduled(fixedDelay = 2000)
  void tick() {
    streams.forEach(
        (emitter, sub) -> {
          try {
            sub.session.getCreationTime();
            var seq =
                db.queryForObject(
                    """
                    select coalesce(max(seq),0) from alerts where tenant=? and exists
                    (select from members where login=? and tenant=? and enabled and notify)
                    """,
                    Long.class,
                    sub.actor.tenant(),
                    sub.actor.login(),
                    sub.actor.tenant());
            emitter.send(SseEmitter.event().name("revision").data(seq));
          } catch (Exception e) {
            streams.remove(emitter);
            emitter.complete();
          }
        });
  }
}
