## What's new for frontend (initiative payments and resources)

### 1. New endpoint: check payment status
`GET /individual/initiative/{initiativeId}/verify/transaction`

Returns a `VerificationPaymentDto`:
```json
{ "status": "PENDING|ONGOING|SUCCESSFUL|FAILED", "amount": 3000.00, "transactionRef": "Project_...",
  "createdAt": "...", "description": "...", "updatedAt": "..." }
```
- `amount` is in naira.
- If the payment turns out to be successful, the initiative is published during this call.
- `404` if the initiative isn't found, isn't the caller's, or has no payment yet.
- After the user returns from checkout, call it every 5–10 seconds until the status is `SUCCESSFUL` or `FAILED`.
- The server re-checks payments on its own for the first 30 minutes. After that, only this endpoint refreshes the status.

| `status` | UI action |
|---|---|
| `PENDING` | Keep the pay option available |
| `ONGOING` | Show "processing" and keep checking |
| `SUCCESSFUL` | Stop checking and show success |
| `FAILED` | Offer a retry via publish |

### 2. Changed behavior: `PATCH /individual/initiative/publish`
What repeat calls return now depends on the last payment:

| Last payment | Result |
|---|---|
| `PENDING` | `201` with the **same** `checkoutUrl` (no new payment) |
| `ONGOING` | **`409 Conflict`** with a message. Don't create a new checkout; check the status instead |
| `FAILED` | `201` with a **new** `checkoutUrl` (retry) |
| `SUCCESSFUL` | `202`, published |

Previously, repeat calls always returned a fresh checkout URL, so any UI that relied on that needs updating. Handle `409` explicitly.

### 3. New field: `quantityDonated`
- `InitiativeResourceDto` is now `resource`, `resourceId`, `quantity` (requested, at least 1) and **`quantityDonated`** (integer, 0 by default).
- It's filled in responses, such as `GET /volunteer/initiative/{initiativeId}/resources`. Leave it out of requests.
- Use it for progress UI, for example `quantityDonated / quantity`.

### 4. New enum
Payment `status`: `PENDING`, `ONGOING`, `SUCCESSFUL`, `FAILED`.

### Where to find the details
The README has these in section 6 (publishing and "Checking payment status") and in section 9 (models and enums).

Two things I can't confirm from here. `InitiativeResourceResponseDto` (the resources endpoint response) is described only as items, services and media, because I haven't seen its fields. The `amount` semantic is documented as naira, but I haven't verified what it shows while the payment is unpaid, so check that before you send this on.