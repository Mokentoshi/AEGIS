# Security and safe use

AEGIS is a single-machine simulation. Use only generated identities and fictional balances. Keep it on loopback. Do not enter real financial or personal information. Report defects privately through GitHub Security Advisories when enabled. Omit credentials, browser cookies, SMTP content and database exports.

## Trust boundaries and STRIDE

| Threat | Control in the demo | Residual risk |
| --- | --- | --- |
| Spoofing | BCrypt local authentication, optional OIDC code flow with PKCE, JWT issuer and audience validation | Demo personas share a generated password. No mandatory MFA. |
| Tampering | Authenticated writes, CSRF token for session requests, parameterized SQL, allowlisted sort, typed money, append-only triggers | Owner can change triggers or rebuild chains. |
| Repudiation | Login, mutation, policy and payment events with actor, timestamp, tenant and SHA-256 predecessor | No external anchoring or signed time. |
| Information disclosure | Server resolves tenant on every operation. Composite FKs and tenant-qualified queries constrain object access. React escapes text. | No database row policies. Actuator metrics, local Kafka, Mailpit and embedded PostgreSQL trust the local machine. |
| Denial of service | Login throttling, bounded page sizes, Hikari pool, declared body limit and Nginx request limit | Native chunked bodies bypass the content-length check. Rate counters are per process. Report exports and full verification can be expensive. |
| Elevation | Eight role names, method-level actor checks, guarded platform organization creation, cross-tenant tests | No dual control. A reviewer with both roles can decide their own payment. Existing sessions survive password changes. |

The native data directory, generated password, downloaded tools, logs and Compose environment are ignored by Git. Local OIDC binds the pre-provisioned subject to agent-4. Login names alone are not trusted as federated identities. Sign-out ends the AEGIS HTTP session. See the [Spring Security CSRF documentation](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html) for the token model. End the separate SSO session in Keycloak. Configure OTP from the account console. Email recovery targets Mailpit only.

Before a shared deployment separate runtime and migration database users, isolate observability networks, remove demo bootstrap and local login, enforce MFA, restrict Keycloak client scopes, enable TLS and secure cookies, protect Kafka with ACLs, configure secret rotation and key management, set retention limits, validate tenant policies at the DB boundary and perform a security review. Helm is a deployment template for isolated experiments. The local profile has no production approval.
