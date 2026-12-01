# Application identity and timezone

## Application identity and email attribution

Set `app.name` to the product or service name shown in operational startup
messages, email subjects and bodies, browser page titles, and the WebAuthn
relying-party label. `make setup` and `make install` ask for this name and use
`JAVARA` if no other name is supplied.

```yaml
spring:
  application:
    name: ${app.name}
app:
  name: Customer Portal
  branding:
    powered-by: JAVARA
```

`app.branding.powered-by` adds a separate “Powered by …” line to notification
emails. It defaults to `JAVARA`; enter `none` during setup or set this property
to an empty string to omit that attribution. JAVARA's internal package,
database, and configuration identifiers are not renamed.
