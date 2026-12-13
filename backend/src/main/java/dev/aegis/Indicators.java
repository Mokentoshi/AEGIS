package dev.aegis;

import io.micrometer.core.instrument.MeterRegistry;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile("!worker & !test")
class Indicators {
  final JdbcTemplate db;
  final AtomicLong queue, review, connections;

  Indicators(JdbcTemplate db, MeterRegistry registry) {
    this.db = db;
    queue = registry.gauge("aegis.outbox.pending", new AtomicLong());
    review = registry.gauge("aegis.review.pending", new AtomicLong());
    connections = registry.gauge("aegis.postgres.sessions", new AtomicLong());
  }

  @Scheduled(fixedDelay = 10000)
  void measure() {
    db.query(
        """
        select (select count(*) from outbox),(select count(*) from incidents where stage<>'CLOSED'),
        (select count(*) from pg_stat_activity where datname=current_database())
        """,
        r -> {
          queue.set(r.getLong(1));
          review.set(r.getLong(2));
          connections.set(r.getLong(3));
        });
  }
}
