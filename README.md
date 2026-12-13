<img src="frontend/app/icon.svg" width="64" alt="AEGIS">

[Quick start](#run-on-windows-x64) · [Demo](#five-minute-walkthrough) · [API](docs/api.md) · [Design](docs/architecture/README.md) · [Tests](docs/testing.md)

# AEGIS

**Intelligence. Security. Reliability.** · [Русская версия](README.ru.md)

AEGIS is a local financial operations sandbox. Follow a synthetic payment from an idempotent API request to a risk decision, a balanced journal pair and a Kafka delivery. Put the notification worker offline, continue processing payments and watch the projection catch up after restart.

**Scope** · Working portfolio preview. Two Java processes share PostgreSQL. All funds, organizations and addresses are fictional. No external bank or payment integration. See [verification](docs/testing.md), [implementation status](DEVELOPMENT_STATUS.md) and [security boundaries](SECURITY.md).

![Dashboard with real PostgreSQL data](docs/media/dashboard.png)

## Run on Windows x64

Use PowerShell 7 from the repository root. Set JAVA_HOME to a JDK 25 installation. The existing development workspace detects its own portable JDK. Maven, Node and optional services are downloaded to .tools with pinned archive checksums. Allow network access for npm and Maven. A reasonable starting budget is 4 cores, 8 GiB free memory for the full profile and 10 GiB disk. These are estimates. The tested host had 32 GiB RAM.

```powershell
./scripts/start.ps1 -Full
```

Open [the console](http://127.0.0.1:3000). Use 127.0.0.1 consistently for OIDC callbacks. Read the generated password locally with `Get-Content .local/password`. Stop with `./scripts/stop.ps1`. Omit -Full for core API, consumer, PostgreSQL, Kafka and Next.js only. Do not mix native and Compose profiles on the same ports. Native PostgreSQL persists across restarts. Keep .local/password paired with the original databases.

| Sign-in | Access |
| --- | --- |
| admin | Platform administrator for Atlas Capital |
| viewer | Read-only Atlas account |
| north | North Labs administrator, independent tenant |
| Continue with Keycloak → analyst | Federated financial analyst mapped by subject to agent-4, full native profile |

[Grafana](http://127.0.0.1:3100/d/aegis-ops) uses admin and the same generated **demo-only** password. [Mailpit](http://127.0.0.1:8025) captures email. [Prometheus](http://127.0.0.1:9090) scrapes ports 8080 and 8081. [Keycloak account](http://127.0.0.1:8180/realms/aegis/account/) manages the federated user's authenticator and sessions. The default local identities do not have MFA.

## Five-minute walkthrough

1. Open Accounts and note available and reserved amounts for two active USD accounts.
2. Submit 12.34 with a new request key. Open the timeline and journal. Reverse once and observe the second pair.
3. Submit about 20,000 from a different lightly used account. Scores 60–89 create holds. At 90 or higher AEGIS rejects immediately. Recent behavior can change the outcome.
4. Open Fraud Investigation, claim a case, comment and approve or reject. Verify integrity in Audit Logs. Trace the payment ID through the event history, Live Operations and Mailpit.
5. Run the simulator from Live Operations. Stop it before running `./scripts/recovery.ps1` in the full profile. The exercise interrupts the worker and generates a real virtual transfer.

![Recorded browser workflow](docs/media/demo.gif)

[Light theme](docs/media/light.png) · [Mobile](docs/media/mobile.png) · [Risk](docs/media/risk.png) · [Review](docs/media/review.png)

## Design

```mermaid
flowchart LR
 Browser --> Next --> API
 API --> Keycloak
 API --> PG[(PostgreSQL)]
 API -->|outbox| Kafka --> Worker
 Worker --> PG
 Worker --> Mailpit
 Grafana --> Prometheus
 Prometheus --> API
 Prometheus --> Worker
```

- **API** · Java 25, Spring Boot 3.5.16, Security, JDBC, Validation, Flyway, Actuator and virtual threads. Spring transactions cover account locks, reservations, risk, investigation, postings, audit and outbox. The SQL journal is authoritative. Money uses BigDecimal with exactly two decimal places. The API rejects excess precision.
- **Worker** · Same artifact with the worker profile. Spring Kafka consumes versioned events into a deduplicated SQL projection. A separate queue sends synthetic messages with retry. SSE supplies revision notifications to the console.
- **Console** · Next.js 16, React 19, strict TypeScript, Tailwind, Radix-based button, TanStack Query, Zustand, React Hook Form, Zod, ECharts, Framer Motion and Lucide. Charts use live backend aggregates and local world-atlas geography.
- **Operations** · Actuator, structured JSON logs, correlation headers, Prometheus rules and provisioned Grafana panels. The full native profile exports spans via the [OpenTelemetry Java agent](https://opentelemetry.io/docs/zero-code/java/agent/) to [Jaeger](http://127.0.0.1:16686). Run `./scripts/trace.ps1` to create a transfer and verify propagation through both JVMs. K6, JaCoCo, JUnit, AssertJ, Mockito, ArchUnit, MockMvc and Playwright provide evidence.

[Architecture, C4, ER and sequence diagrams](docs/architecture/README.md) · [Accounting ADR](docs/adr/0001-accounting.md) · [Messaging ADR](docs/adr/0002-events.md) · [API guide](docs/api.md) · [OpenAPI snapshot](docs/openapi.json) · [Interview guide, RU](docs/interview.ru.md)

Compatibility references include [Spring Boot requirements](https://docs.spring.io/spring-boot/3.5/system-requirements.html), [Next.js prerequisites](https://nextjs.org/docs/app/getting-started/installation) and [Keycloak distribution](https://www.keycloak.org/downloads).

## Dataset

An empty demo database seeds 120 identities, 80 accounts and 1,800 historical transfers. Seed numbers and patterns are deterministic, timestamps are relative to the import minute. Set SEED_USERS, SEED_ACCOUNTS and SEED_TX before the first launch. The intended large parameters are 10000, 25000 and 1000000. The million-row run is unverified. Use a separate database and allow for a large transaction. Imported history has final snapshots and simplified synthetic scores. New payments go through the full workflow. New accounts start at zero. There is no FX conversion.

## Containers and cluster

`./scripts/compose.ps1` generates an ignored .env and builds Compose with monitoring. Access the web app through Nginx on 3000. Use DEMO_PASSWORD from .env. This profile uses local login only. Native -Full adds Keycloak. Compose config validated, image builds and container runtime unverified.

For an isolated cluster, create the namespace from kubernetes/namespace.yaml, publish both images to a private registry, provision PostgreSQL and Kafka externally and supply an aegis-config Secret with DB_URL, DB_USER, DB_PASSWORD, BROKERS and optional bootstrap variables. Set image references in helm/aegis/values.yaml and use `helm upgrade --install aegis helm/aegis -n aegis`. Port-forward service/web 3000:3000. The chart owns deployments and internal services only. CI definitions build, test, generate a CycloneDX SBOM and scan images. Check the Actions tab for the latest run.

## Evidence and next work

Nine Java tests passed. Browser checks cover local and OIDC login plus review and reversal. Short direct list-read trials at targets 100, 500 and 1,000/s achieved 99.78, 498.16 and 994.44 HTTP/s. p95 was 5.76, 5.64 and 3.71 ms respectively. [Raw measurements, scope and commands](docs/testing.md).

Known limitations include a shared database, single publisher, local-only credentials, ephemeral native Kafka, capped admin lists, browser-side reports and incomplete infrastructure instrumentation. The next milestones are reproducible Linux container tests, mandatory federated security, durable broker recovery, PostgreSQL tenant policies, large-data write tests and independent service extraction where justified. See [the full gap list](DEVELOPMENT_STATUS.md).
