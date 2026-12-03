# Tutorial: Create your first shared tenant

## What you will do

Create a tenant, accept its invitation, and make a tenant-scoped API request.
This tutorial uses the built-in authentication API and Bearer tokens.

**Difficulty:** Intermediate | **Time:** About 30-45 minutes, plus email delivery

This is a separate setup path from the
[first API tutorial](first-api-workflow.md), which uses `SINGLE` mode. Choose
`SHARED` before the database's first startup. Do not switch an existing
`SINGLE` database to `SHARED`; see the
[shared-mode onboarding guide](../guide/shared-tenant-onboarding.md).

## Before you start

- Have Docker installed and running. The installer uses it to start the
  local PostgreSQL and Redis services.
- Make sure ports `5432`, `6379`, and `8080` are available on your computer.
- Have an SMTP account that can send email, plus access to the inboxes you
  will use for the platform administrator and tenant administrator.
- Use a new local database for this tutorial. Do not point it at a database
  that already contains JAVARA data, and do not change an existing `SINGLE`
  installation to `SHARED`.
- Run the commands in a terminal. The `git clone` command creates a new
  `javara` folder; if you already have this repository, open its folder and
  skip the clone command.

## Who does what

```text
JAVARA installation
  -> Platform ADMIN: manages the installation and creates a tenant
       -> Tenant ADMIN: manages members of that tenant
            -> USER: a member who uses tenant APIs
```

Tenant API requests include two separate pieces of information:

- `Authorization: Bearer ...` identifies the signed-in person.
- `X-Tenant-Key` selects which tenant the request is about. It does not replace
  sign-in or the permission check.

## 1. Install JAVARA in shared mode

Clone JAVARA and run the local installer:

```bash
git clone https://github.com/elsyahtech/javara.git
cd javara
make install
```

Choose these options when prompted:

- **Organization mode:** choose `shared`.
- **Service-to-service authentication:** choose `N`. Shared mode requires
  this feature to be disabled.
- **Token transport:** choose `bearer` for the API requests below.
- **Initial administrator:** enter an email and password for the platform
  administrator.
- **SMTP:** enter your email service's host, port, username, and password. The
  password prompt does not echo input. For Gmail, use an App Password.

The installer starts PostgreSQL and Redis, writes all four SMTP values to the
Git-ignored `config/application.yml`, and does not start the API. It checks
that the SMTP settings are present but does not test mail delivery. Keep the
config file private; you do not need to edit it again for this tutorial.
See the [email guide](../guide/email-and-verification.md) for provider
details.

## 2. Create the first tenant

Run the command in an interactive terminal:

```bash
make tenant-setup
```

Enter the tenant details when prompted:

- **Tenant key:** enter a unique key, such as `acme-demo`.
- **Display name:** enter a name, such as `Acme Demo`.
- **Account identity model:** press Enter to use `GLOBAL`.
- **Member registration policy:** press Enter to use `ADMIN_INVITE`.
- **Initial tenant administrator email:** enter an address whose inbox you
  can access. Use a different address from the platform administrator to
  receive and test the invitation.

JAVARA creates the tenant and emails a single-use invitation to the initial
tenant administrator. Record the tenant key. The command starts the application
for setup and then exits.

## 3. Start the API and accept the invitation

Start JAVARA and leave it running:

```bash
make run
```

Copy the token from the invitation email. Accept the invitation in a second
terminal:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/invitations/accept \
  -H "Content-Type: application/json" \
  -d '{"token":"<INVITATION_TOKEN>","password":"<NEW_PASSWORD>"}'
```

Replace both values locally. For a new account, set its password in this
request. For an existing account, use its current password. Do not send
`X-Tenant-Key` to this endpoint. The token is single-use and expires after
seven days.

Expect `200 OK`. The response includes `data.tenantKey`.

## 4. Sign in to the tenant

Use the tenant key from `make tenant-setup` or `data.tenantKey`:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/login \
  -H "X-Tenant-Key: acme-demo" \
  -H "Content-Type: application/json" \
  -d '{"email":"<TENANT_ADMIN_EMAIL>","password":"<TENANT_ADMIN_PASSWORD>"}'
```

Replace the sample tenant key and account values. Expect `200 OK` with
`data.accessToken`.

## 5. Check tenant-scoped access

Copy the access token from the login response. Keep it private. Use it with
the tenant key to list tenant members:

```bash
curl -i http://localhost:8080/api/v1/users \
  -H "X-Tenant-Key: acme-demo" \
  -H "Authorization: Bearer <TENANT_ADMIN_ACCESS_TOKEN>"
```

Expect `200 OK`; the response lists members of that tenant. The bootstrap
platform administrator is not automatically a member if you used a different
email for the tenant administrator.

To invite another member, use the
[shared-mode onboarding guide](../guide/shared-tenant-onboarding.md#7-add-another-member-to-an-existing-tenant).
Do not rerun `make tenant-setup` for an existing tenant.
