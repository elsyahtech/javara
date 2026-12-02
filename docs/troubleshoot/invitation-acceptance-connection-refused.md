# Invitation acceptance returns `ECONNREFUSED 127.0.0.1:8080`

`make tenant-setup` provisions the tenant and sends the invitation, then shuts
down its temporary application. If you call the acceptance endpoint after
that command exits, no API is listening on port `8080`, so the request cannot
connect. A connection refusal does not consume the single-use invitation
token.

Start the API and leave it running:

```bash
make run
```

Then retry `POST /api/v1/auth/invitations/accept` with the invitation token and
password in the JSON body. Do not rerun `make tenant-setup`; the existing
invitation remains valid until accepted, revoked, or expired. If `make run`
fails, resolve its startup error first and preserve the invitation.
