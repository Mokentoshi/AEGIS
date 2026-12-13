# Runtime design

## C4 context

```mermaid
C4Context
 Person(operator,"Operator","Initiates virtual payments")
 Person(reviewer,"Risk manager","Investigates holds")
 System(system,"AEGIS","Tenant-scoped operations")
 System_Ext(idp,"Keycloak","Optional OIDC provider")
 System_Ext(mail,"Mailpit","Local SMTP sink")
 Rel(operator,system,"Submits instructions")
 Rel(reviewer,system,"Records decisions")
 Rel(system,idp,"Authorization Code + PKCE")
 Rel(system,mail,"Synthetic mail")
```

## Containers and dependencies

```mermaid
flowchart LR
 browser -->|same origin| next[Next.js]
 next -->|REST and SSE| api[Spring MVC API]
 api -->|PKCE and JWT| kc[Keycloak]
 api -->|transaction| db[(PostgreSQL)]
 api -->|poll committed outbox| db
 api -->|tenant:aggregate_id| kafka[Kafka aegis.v1]
 kafka --> worker[Spring notification worker]
 worker -->|idempotent insert| db
 worker -->|SMTP| mp[Mailpit]
 worker -->|exhausted retries| dlt[Kafka aegis.v1.DLT]
 grafana --> prom[Prometheus]
 prom --> api
 prom --> worker
```

The API contains identity, accounts, ledger, transaction orchestration, investigation, risk, reporting and audit modules. A second JVM runs the notification projection and sender. Both use the same schema and migration history. In Compose, Nginx routes /api directly to the core. Native Windows uses the Next rewrite. The API can continue accepting writes while Kafka is down as long as PostgreSQL can store the backlog.

## Persistence

```mermaid
erDiagram
 TENANTS ||--o{ MEMBERS : authorizes
 TENANTS ||--o{ ACCOUNTS : owns
 TENANTS ||--o{ RULES : weighs
 ACCOUNTS ||--o{ TRANSFERS : source
 ACCOUNTS ||--o{ TRANSFERS : destination
 TRANSFERS ||--o| INCIDENTS : flags
 TRANSFERS ||--o{ JOURNAL : posts
 JOURNAL ||--|{ LEGS : expands
 TENANTS ||--o{ AUDIT : chains
 AUDIT ||--o| OUTBOX : schedules
 ALERTS ||--o{ MAIL_QUEUE : fans_out
 TRANSFERS {
   text tenant PK
   text id PK
   text request_key
   text actor
   numeric amount
   int score
   text state
 }
 JOURNAL {
   text tenant PK
   text id PK
   boolean reversal PK
   text debit
   text credit
   numeric amount
 }
 ACCOUNTS {
   text tenant PK
   text id PK
   numeric opening
   numeric balance
   numeric reserved
   bigint version
 }
```

## Review and eventual delivery

```mermaid
sequenceDiagram
 actor Op as Operator
 participant API
 participant PG as PostgreSQL
 actor RM as Reviewer
 participant K as Kafka
 participant N as Worker
 Op->>API: POST /transactions + unique key
 API->>PG: Lock key, then sorted account pair
 API->>PG: Score using recent account history
 alt soft hold
 API->>PG: Reserve funds + incident + audit + outbox
 PG-->>API: Commit
 API-->>Op: UNDER_REVIEW
 RM->>API: POST /transactions/id/approve
 API->>PG: Lock transfer, pair and confirm state
 API->>PG: Release hold + immutable pair + audit + outbox
 else low risk
 API->>PG: Reserve, release, post pair in same transaction
 else invalid or score ≥90
 API->>PG: Record rejection without debit
 end
 PG-->>API: Commit
 API->>K: Publish committed events
 K-->>API: Acknowledge
 API->>PG: Remove outbox rows
 K->>N: Deliver possibly more than once
 N->>PG: Insert alert on conflict do nothing
 N->>N: Commit offset after handler returns
```

## Event contract

The Kafka value is JSON with integer version 1, bigint seq, tenant, actor, aggregate_id, kind, detail and ISO timestamp at. Key is tenant:aggregate_id. Each transition produces a named event. A producer timeout can duplicate delivery. A single publisher walks committed rows in sequence order. Failed sends delay the head with exponentially increasing random backoff. The consumer projects one record per seq. Invalid input that throws after retries goes to the same partition on the DLT. Unsupported versions are filtered by SQL and need a migration before producers change. SMTP can duplicate if the process dies after sending and before acknowledging the queue row. Delivery has a bounded retry count of eight.

## Operational walkthrough

Submit a payment and copy its ID. Search the audit page for that ID, then compare its sequence numbers with /api/alerts. The latter is a recent window of the Kafka projection. Verify the journal from Audit Logs. Inspect process and consumer metrics in Grafana. In native full mode run ./scripts/trace.ps1. The API places sampled trace and parent span IDs in outbox columns. TraceLink restores that context for publication. The Java agent propagates it over Kafka. The script queries Jaeger for both process names. Spans are held in memory and expire on restart or eviction.
