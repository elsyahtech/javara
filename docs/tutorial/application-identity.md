# Tutorial: Set the application name and timezone

Change the name shown in JAVARA email and startup messages, then set the
application timezone.

## 1. Edit the local configuration

Open `config/application.yml`. Change the existing `app` values; do not add a
second `app` key:

```yaml
app:
  name: Acme Portal
  branding:
    powered-by: Acme
  time-zone: Asia/Jakarta
```

Use an IANA timezone such as `UTC` or `Asia/Jakarta`. Set
`powered-by: ''` to remove the email attribution.

## 2. Restart and verify

Restart JAVARA:

```bash
make run
```

Check a newly generated email or startup message. It should use the new
application name. The timezone applies to application date/time behavior; it
does not change the database server's timezone.

See the [application identity guide](../guide/application-identity.md) for
branding and timezone details.
