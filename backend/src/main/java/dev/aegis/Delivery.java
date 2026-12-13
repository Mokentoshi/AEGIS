package dev.aegis;

import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.backoff.FixedBackOff;

@Component
@Profile("!worker & !test")
class Delivery {
  final JdbcTemplate db;
  final KafkaTemplate<String, String> kafka;

  Delivery(JdbcTemplate db, KafkaTemplate<String, String> kafka) {
    this.db = db;
    this.kafka = kafka;
  }

  @Scheduled(fixedDelay = 350)
  void publish() {
    for (var event :
        db.queryForList(
            """
            select seq,tenant||':'||aggregate_id k,(to_jsonb(a)-'previous'-'hash'||'{"version":1}'::jsonb)::text payload,
            trace_id,parent_id,due<=now() ready,attempts from outbox join audit a using(seq) order by seq limit 100
            """)) {
      if (!(boolean) event.get("ready")) return;
      try (var scope = TraceLink.restore(event)) {
        kafka
            .send("aegis.v1", (String) event.get("k"), (String) event.get("payload"))
            .get(5, TimeUnit.SECONDS);
        db.update("delete from outbox where seq=?", event.get("seq"));
      } catch (Exception e) {
        int delay =
            ThreadLocalRandom.current()
                .nextInt(1, 2 + (1 << Math.min(7, (int) event.get("attempts"))));
        db.update(
            "update outbox set attempts=attempts+1,due=now()+? * interval '1 second' where seq=?",
            delay,
            event.get("seq"));
        org.slf4j.LoggerFactory.getLogger(Delivery.class)
            .warn("Retry event {} in {} s", event.get("seq"), delay);
        return;
      }
    }
  }
}

@Configuration
@Profile("worker")
class Recovery {
  @Bean
  DefaultErrorHandler retries(KafkaTemplate<String, String> template) {
    return new DefaultErrorHandler(
        new DeadLetterPublishingRecoverer(template), new FixedBackOff(1000, 3));
  }
}

@Component
@Profile("worker")
class Inbox {
  final JdbcTemplate db;

  Inbox(JdbcTemplate db) {
    this.db = db;
  }

  @KafkaListener(topics = "aegis.v1", groupId = "alerts-v1")
  void consume(String payload) {
    db.update(
        """
        insert into alerts select seq,tenant,kind,aggregate_id,detail,at from jsonb_to_record(?::jsonb)
        as e(seq bigint,tenant text,kind text,aggregate_id text,detail text,at timestamptz,version int)
        where version=1 on conflict(seq) do nothing
        """,
        payload);
  }
}
