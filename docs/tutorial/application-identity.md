# Tutorial: Set the application name and timezone

## What you will do

Change the name and attribution shown in newly generated JAVARA emails, then
set the timezone used by application date and time behavior.

**Difficulty:** Beginner | **Time:** About 10-15 minutes, plus email delivery

## Before you start

- Use a local JAVARA checkout with its setup already completed.
- Run the commands in a terminal opened at the JAVARA repository root, the
  folder that contains `Makefile`.
- Be able to edit `config/application.yml` and restart the local server.
- Have the local SMTP configuration working and be able to open the test
  account's inbox. This is needed to verify the changed email branding.
- Keep the existing configuration. Change the values under its current
  `app:` section; do not replace the whole file or add a second `app:` key.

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

If JAVARA is running, stop it with `Ctrl+C` in its terminal. Then start it
again from the repository root:

```bash
make run
```

Send a new test email and check its subject, body, or footer for the name and
attribution you entered. Old emails do not change. The timezone applies to
application date/time behavior; it does not change the database server's
timezone or necessarily change timestamps that are explicitly returned in
UTC.

See the [application identity guide](../guide/application-identity.md) for
branding and timezone details.
