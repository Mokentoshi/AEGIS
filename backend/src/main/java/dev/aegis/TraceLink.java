package dev.aegis;

import io.opentelemetry.api.trace.*;
import io.opentelemetry.context.*;
import java.util.Map;

/** Resume the originating HTTP span after crossing the durable outbox. */
final class TraceLink {
  static Scope restore(Map<String, Object> row) {
    var trace = (String) row.get("trace_id");
    var parent = (String) row.get("parent_id");
    if (trace == null || parent == null) return Context.root().makeCurrent();
    var remote =
        SpanContext.createFromRemoteParent(
            trace, parent, TraceFlags.getSampled(), TraceState.getDefault());
    return Context.root().with(Span.wrap(remote)).makeCurrent();
  }
}
