## What's new for frontend (volunteer verification, initiative payments, resources, stats and filters)

### 1. Changed request: volunteer verification needs more fields
`POST /volunteer/profile/initiate/verification` now requires five more fields in the `VolunteerVerificationDto` body. Requests without them fail validation, so update the verification form before this ships.

| Field | Values |
|---|---|
| `profileUrl` | A valid URL of the volunteer's profile photo |
| `dateOfBirth` | A date, `YYYY-MM-DD` (it was optional before) |
| `gender` | `Male`, `Female` |
| `educationLevel` | `Basic`, `Secondary`, `OND_HND`, `BSC`, `MASTERS`, `Doctorate` |
| `employmentLevel` | `Employed`, `Self_Employed`, `Entrepreneur`, `Student`, `Unemployed`, `Retired` |

```json
{ "idType": "NIN", "idNumber": "<NIN>", "firstname": "Ada", "lastname": "Obi",
  "dateOfBirth": "1995-04-12", "gender": "Female", "educationLevel": "BSC",
  "employmentLevel": "Self_Employed", "profileUrl": "https://...", "callbackUrl": "https://..." }
```

- Enum values are case-sensitive. Send them exactly as listed, for example with a dropdown, not free text.
- For `profileUrl`, get an upload signature with `GET /volunteer/media/upload/signature`, upload the photo and send the resulting URL. The server saves it as the volunteer's `profileUrl` straight away, so it replaces any existing profile picture each time verification is initiated.
- `gender`, `educationLevel`, `employmentLevel` and `dateOfBirth` are saved on the verification session. They are copied onto the volunteer only when verification succeeds, and `GET /volunteer/profile` does not return them.
- Resubmitting before payment completes replaces the earlier values.
- `individualLogo` is a separate field and is still optional.

### 2. New endpoint: check payment status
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

### 3. Changed behavior: `PATCH /individual/initiative/publish`
What repeat calls return now depends on the last payment:

| Last payment | Result |
|---|---|
| `PENDING` | `201` with the **same** `checkoutUrl` (no new payment) |
| `ONGOING` | **`409 Conflict`** with a message. Don't create a new checkout; check the status instead |
| `FAILED` | `201` with a **new** `checkoutUrl` (retry) |
| `SUCCESSFUL` | `202`, published |

Previously, repeat calls always returned a fresh checkout URL, so any UI that relied on that needs updating. Handle `409` explicitly.

### 4. New field: `quantityDonated`
- `InitiativeResourceDto` is now `resource`, `resourceId`, `quantity` (requested, at least 1) and **`quantityDonated`** (integer, 0 by default).
- It's filled in responses, such as `GET /volunteer/initiative/{initiativeId}/resources`. Leave it out of requests.
- Use it for progress UI, for example `quantityDonated / quantity`.

### 5. New enum
Payment `status`: `PENDING`, `ONGOING`, `SUCCESSFUL`, `FAILED`.

### 6. New endpoints: dashboard stats
Both return a `ProjectStats` object of four int64 counts: `publishableProjects`, `pendingApplications`, `pendingDonations`, `acceptedDonations`.

- `GET /organization/projects/stats`
- `GET /individual/initiative/stats`

The fields mean different things by role:

| Field | Organization | Individual |
|---|---|---|
| `publishableProjects` | Projects in `DRAFT` | Initiatives whose `reviewStatus` is `Approved` |
| `pendingApplications` | Applications with status `APPLIED` | Applications with status `APPLIED` on the creator's initiatives |
| `pendingDonations` | Always `0` | Donations in `Pending_acceptance` |
| `acceptedDonations` | Always `0` | Donations in `Promised_Accepted` |

Example responses (illustrative values):

`GET /organization/projects/stats`
```json
{ "publishableProjects": 3, "pendingApplications": 12, "pendingDonations": 0, "acceptedDonations": 0 }
```

`GET /individual/initiative/stats`
```json
{ "publishableProjects": 2, "pendingApplications": 5, "pendingDonations": 4, "acceptedDonations": 9 }
```

Both need the caller's normal auth and take no parameters. Don't show donation counts in the organization UI; they are always `0`.

### 7. New `status` filters
- `GET /organization/projects/applicants?status=` accepts `APPLIED` (default), `APPROVED` or `REJECTED`. The default matches the old behavior, so existing calls still work.
- `GET /individual/initiative/applications?status=&pageNum=&pageSize=` accepts `APPLIED` (default), `APPROVED` or `REJECTED`. The default matches the old behavior, so existing calls still work; pass `status` to list approved or rejected applications. Page size is still 30 by default.
- `GET /individual/initiative/participants?status=` accepts `IN_PROGRESS` (default), `COMPLETED` or `REJECTED`. **This is a behavior change:** the list used to return participants of every status. Without `status` you now get only `IN_PROGRESS`, so call it once per status for any tab or view that shows completed or rejected participants. It is not paged.
- `GET /organization/projects/participants?status=&pageNumber=&pageSize=` accepts `IN_PROGRESS` (default), `COMPLETED` or `REJECTED`. **This is a behavior change:** the list used to return participants of every status. Without `status` you now get only `IN_PROGRESS`, so call it once per status for any tab or view that shows completed or rejected participants.

### 8. Changed behavior: accept and reject check ownership
These now only work on applications that belong to the caller:

- `PATCH /organization/projects/application/{id}/accept` and `/reject`: the application must be for the caller's organization.
- `PATCH /individual/initiative/applications/{id}/accept` and `/reject`: the application must be for one of the caller's initiatives. Otherwise it fails with "initiative does not exist" and nothing changes.

Normal flows are unaffected, because the IDs come from the caller's own applicant lists. Handle the failure case rather than assuming success.

### Where to find the details
The README has these in section 3 (volunteer verification), section 5 (organization endpoints and the ownership note), section 6 (initiative endpoints, publishing and "Checking payment status") and section 9 (models and enums, including `ProjectStats`).

Two things I can't confirm from here. `InitiativeResourceResponseDto` (the resources endpoint response) is described only as items, services and media, because I haven't seen its fields. The `amount` semantic is documented as naira, but I haven't verified what it shows while the payment is unpaid, so check that before you send this on.