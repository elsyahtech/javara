# Invitation acceptance returns `X-Tenant-Key is required`

In `SHARED` mode, `POST /api/v1/auth/invitations/accept` is exempt from the
tenant-header requirement because the invitation token identifies the tenant.
Send the exact endpoint path with a JSON body containing `token` and
`password`; do not put the invitation token in `X-Tenant-Key`. The acceptance
request does not need that header.

If the exact request still returns this error, verify the HTTP method and path,
including any application context path, trailing slash, or punctuation copied
after the URL. The URL must end exactly with `/api/v1/auth/invitations/accept`.
The filter only exempts that path; another path is treated as an ordinary
tenant API request and requires the actual tenant key in `X-Tenant-Key`. Do
not share the invitation token when asking for help.
