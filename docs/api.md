# HTTP API

Use the same origin as the UI for /api routes. The native API listens on 127.0.0.1:8080. [Generated OpenAPI](openapi.json) is also served at /v3/api-docs behind authentication. The generated map responses are generic. The examples below specify the main workflow.

## Local authenticated session

Run in PowerShell 7. The example creates a virtual transfer.

```powershell
$base = 'http://127.0.0.1:3000/api'
$csrf = Invoke-RestMethod "$base/token" -SessionVariable s
Invoke-RestMethod "$base/login" -WebSession $s -Method Post -Body @{
  username='admin'
  password=(Get-Content .local/password)
  _csrf=$csrf.token
}
$headers = @{
  'X-CSRF-TOKEN'=(Invoke-RestMethod "$base/token" -WebSession $s).token
  'Idempotency-Key'=[guid]::NewGuid().ToString()
}
$payment = @{src='AC-1001';dst='AC-1002';amount='12.34';country='US'} | ConvertTo-Json
$tx = Invoke-RestMethod "$base/transactions" -WebSession $s -Headers $headers -Method Post -ContentType 'application/json' -Body $payment
Invoke-RestMethod "$base/transactions/$($tx.id)" -WebSession $s
```

Repeat the POST with identical headers and payload to retrieve the current state without new posting. A changed payload under the same key returns 409. A business rejection is a successful HTTP response containing state REJECTED. Input errors use 400, unauthenticated calls 401, denied actions 403 and missing objects 404. Some servlet/security errors use the default Spring response. Check the X-Correlation-ID header.

| Route relative to /api | Contract |
|---|---|
| GET /me, POST /logout | Session profile, end session |
| GET /overview | days 1, 7, 30 or 90 and currency USD, EUR or GBP |
| GET /transactions | q, state, account, currency, days, sort created/oldest/amount/risk, zero-based page, size 1–1000 |
| GET /transactions/{id} | payment, journal, events |
| POST /transactions/{id}/{action} | JSON note, actions claim, comment, approve, reject or reverse |
| GET/POST /accounts | Search q or create label and currency |
| POST /accounts/{id} | active, ceiling and version for optimistic checks |
| GET /incidents | Most recent 200 cases, active first |
| GET/POST /rules | Read or set name and integer weight 0–100 |
| GET /alerts, GET /stream | Latest 50 projected messages and SSE revision |
| POST /preferences?notify=true | Per-user notification opt-in |
| GET /audit, GET /verify | Search q and verify tenant chain plus balances |
| GET /metrics | API process totals and projection counts |
| GET/POST /members | Search, create or update login, role, enabled and optional password |
| GET/POST /organizations | Super admin only, create with name, login and password |

**Roles.** SUPER_ADMIN can create organizations. ADMINISTRATOR manages tenant users, rules and operations. OPERATOR creates payments and manages accounts. RISK_MANAGER edits rules and resolves incidents. COMPLIANCE_OFFICER resolves incidents and reads audit. AUDITOR reads audit and infrastructure. FINANCIAL_ANALYST and VIEWER currently share read-only business access. The tenant comes from authenticated membership. An OIDC subject must be prebound. The optional JWT decoder expects the configured issuer and aegis audience.
