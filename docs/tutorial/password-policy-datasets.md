# Tutorial: Configure password-policy datasets

Replace the local sample datasets with approved password-policy files before
using JAVARA beyond local development.

## Before you start

Prepare two UTF-8 files from an approved source:

- A common-password list with at least 3,000 distinct passwords, one per line.
- A breached-password list with one SHA-1 digest per line.

Do not use a production user's password as a test value.

## 1. Install the datasets

Copy the files into the ignored local configuration directory:

```bash
mkdir -p config/security
cp /path/to/approved-common-passwords.txt config/security/common-passwords.txt
cp /path/to/approved-breached-password-hashes.txt config/security/breached-password-hashes.txt
chmod 600 config/security/common-passwords.txt config/security/breached-password-hashes.txt
```

Replace the source paths with the actual files you obtained.

## 2. Disable sample-data mode

In the existing `app.security.password-policy` section of
`config/application.yml`, set:

```yaml
sample-data: false
common-passwords-file: ./config/security/common-passwords.txt
breached-password-hashes-file: ./config/security/breached-password-hashes.txt
```

Do not add another `app` or `password-policy` key. Keep the files out of Git.

## 3. Restart and verify

Start JAVARA:

```bash
make run
```

Startup should complete without a password-policy dataset error. If it fails,
check that both paths are readable and that the common-password file meets the
minimum size requirement.

See the [production password-policy guide](../guide/production-and-adoption.md#password-policy-datasets)
for file formats and coverage limitations.
