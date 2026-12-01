# Password storage

JAVARA stores password hashes, not plaintext passwords. New and updated
passwords use the configured algorithm; the default is Argon2.

Configure the algorithm in `config/application.yml`:

```yaml
app:
  security:
    password:
      algorithm: ARGON2
```

Supported values are `ARGON2` and `BCRYPT`; the setting is case-insensitive.
Argon2 is the recommended default. SHA-256 and MD5 are accepted only to verify
legacy hashes and cannot be selected for new password hashes.

| Format | Prefix or form | Usage |
|---|---|---|
| Argon2 | `{argon2}` | Default for new passwords |
| BCrypt | `{bcrypt}` or raw `$2...` | Legacy verification and migration |
| SHA-256 | `{sha256}` or `sha256:` | Legacy verification and migration |
| MD5 | `{md5}` or `md5:` | Legacy verification only |
| Raw SHA-256 | 64 hexadecimal characters | Legacy verification |
| Raw MD5 | 32 hexadecimal characters | Legacy verification |

After a successful login, a legacy hash that is eligible for migration is
upgraded to the currently configured algorithm. MD5 hashes remain supported
for verification only and are upgraded after the user's next successful
login.

Password hashing and verification are implemented by `PasswordHashService`
and `PasswordAlgorithm` under the application's security utilities. For
request validation and password length requirements, see
[API and access rules](api-usage.md#request-and-response-format).
