# ADR 002 • Commit an outbox and project notifications separately

Accepted. Email and interactive notifications tolerate delay. Kafka downtime must not lose the fact that money moved. Each committed transition writes audit plus outbox before publishing. Projection uniqueness is enforced in SQL. A crash between acknowledgement and deletion can cause replay. One publisher per schema is supported. Head-of-line blocking is a deliberate simplicity cost.

Balances and report totals are read directly from PostgreSQL. Adding Redis to the balance path would create stale-read hazards. There is no measured search workload justifying OpenSearch. PDF and CSV downloads run in the browser, so persistent object storage is deferred. Bounded queries and verification on real PostgreSQL matter more here than a second storage engine.

Native Kafka is ephemeral. Stopping the entire local broker before delivery can lose acknowledged, unconsumed events. Keep the broker up for the consumer recovery demonstration. Compose defines a broker volume. Neither mode provides multi-node resilience.
