# ADR 001 • Keep money movement in one database transaction

Accepted for the demonstration. The most expensive failure would be approving a transfer without its corresponding journal entry. Account holds, lifecycle, risk snapshot, incident, journal pair and audit/outbox are persisted in one Spring transaction. JDBC exposes the actual PostgreSQL lock order and allows bulk seed statements. We accepted SQL coupling and use Flyway for evolution.

The journal represents two equal legs by construction. The database validates currencies and transfer references, applies both changes and enforces nonnegative available funds. Reversal inserts a second pair with interchanged parties. Reversals can fail if the recipient has already spent the funds. No cross-currency or fractional-cent postings. Imported opening balances are the explicit reconciliation baseline.

The advisory lock for an idempotency key comes first. New transfers then lock accounts in sorted order. Decisions lock the transfer before its accounts. Audit writers acquire the tenant lock before allocating seq. Concurrent account edits use a version predicate. This favors a simple consistency proof at the cost of serializing a hot account and the tenant audit chain.

Alternatives included optimistic retries for all writes, TCC reservations across databases and an orchestrated saga. They would complicate crash recovery and failure testing for this deployment. Revisit when teams need independent data ownership. A future split needs durable commands, explicit release/expiry semantics, reconciliation and fault injection before any ledger boundary moves.
