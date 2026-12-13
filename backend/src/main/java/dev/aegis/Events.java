package dev.aegis;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
record Events(JdbcTemplate db) {
  void emit(Actor actor, String id, String kind, String detail) {
    // Acquire before allocating sequence numbers, including concurrent writers.
    db.queryForList("select pg_advisory_xact_lock(hashtext(?))", actor.tenant());
    var span = io.opentelemetry.api.trace.Span.current();
    span.setAttribute("aegis.aggregate", id);
    var context = span.getSpanContext();
    db.update(
        """
        with event as (insert into audit(tenant,actor,aggregate_id,kind,detail) values(?,?,?,?,?) returning seq)
        insert into outbox(seq,trace_id,parent_id) select seq,?,? from event
        """,
        actor.tenant(),
        actor.login(),
        id,
        kind,
        detail,
        context.isSampled() ? context.getTraceId() : null,
        context.isSampled() ? context.getSpanId() : null);
  }
}
