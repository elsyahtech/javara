#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TEMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TEMP_DIR"' EXIT

fail() {
    printf 'FAIL: %s\n' "$1" >&2
    exit 1
}

assert_file_equals() {
    local expected=$1 actual=$2
    cmp -s "$expected" "$actual" || fail "Files differ: $actual"
}

FIXTURE="$TEMP_DIR/project"
mkdir -p "$FIXTURE/scripts" "$FIXTURE/config/security" "$FIXTURE/bin"
cp "$ROOT_DIR/scripts/setup.sh" "$ROOT_DIR/scripts/jwt-setup.sh" \
    "$ROOT_DIR/scripts/configuration-support.sh" \
    "$ROOT_DIR/scripts/seed-password-policy-samples.sh" "$FIXTURE/scripts/"
cp "$ROOT_DIR/scripts/security-setup.sh" "$FIXTURE/scripts/"
cp -R "$ROOT_DIR/scripts/password-policy-samples" "$FIXTURE/scripts/"
cp "$ROOT_DIR/scripts/tls-setup.sh" "$ROOT_DIR/scripts/mtls-setup.sh" "$FIXTURE/scripts/"

cat > "$FIXTURE/bin/nc" <<'EOF'
#!/usr/bin/env bash
exit 0
EOF
chmod +x "$FIXTURE/bin/nc"

cat > "$FIXTURE/config/application.yml" <<'EOF'
original application config
EOF
cat > "$FIXTURE/config/tls.yml" <<'EOF'
TLS module sentinel
EOF
cat > "$FIXTURE/config/security.yml" <<'EOF'
Security module sentinel
EOF
cp "$FIXTURE/config/application.yml" "$TEMP_DIR/application-before-cancel.yml"
cp "$FIXTURE/config/tls.yml" "$TEMP_DIR/tls-before-setup.yml"
cp "$FIXTURE/config/security.yml" "$TEMP_DIR/security-before-setup.yml"

SECURITY_FIXTURE="$TEMP_DIR/security-setup"
mkdir -p "$SECURITY_FIXTURE/scripts" "$SECURITY_FIXTURE/config"
cp "$ROOT_DIR/scripts/security-setup.sh" \
    "$ROOT_DIR/scripts/configuration-support.sh" "$SECURITY_FIXTURE/scripts/"
cat > "$SECURITY_FIXTURE/config/application.yml" <<'EOF'
spring:
  config:
    import: optional:file:./config/database.yml
EOF
printf '%s\n' 'original security settings' > "$SECURITY_FIXTURE/config/security.yml"

security_setup_input() {
    local deletion_mode=$1 recovery_mode=${2:-DISABLED}
    printf 'y\n'
    # Idle timeout and absolute lifetime each ask for a value after their enabled toggle.
    for _ in {1..6}; do
        printf '\n'
    done
    printf '%s\n' "$deletion_mode"
    for _ in {1..17}; do
        printf '\n'
    done
    printf '%s\n' "$recovery_mode"
    printf 'Y\n'
}

if security_setup_input '' \
        | (cd "$SECURITY_FIXTURE" && bash scripts/security-setup.sh) \
            >"$TEMP_DIR/security-setup-soft.log" 2>&1; then
    :
else
    cat "$TEMP_DIR/security-setup-soft.log" >&2
    fail "Security setup failed with the default SOFT role-deletion mode"
fi
grep -Fq '      deletion-mode: SOFT' "$SECURITY_FIXTURE/config/security.yml" \
    || fail "Security setup did not persist the SOFT role-deletion mode"
grep -Fq 'optional:file:./config/security.yml' \
    "$SECURITY_FIXTURE/config/application.yml" \
    || fail "Security setup did not import its runtime configuration"

if security_setup_input 'HARD' \
        | (cd "$SECURITY_FIXTURE" && bash scripts/security-setup.sh) \
            >"$TEMP_DIR/security-setup-hard.log" 2>&1; then
    :
else
    cat "$TEMP_DIR/security-setup-hard.log" >&2
    fail "Security setup failed with HARD role-deletion mode"
fi
grep -Fq '      deletion-mode: HARD' "$SECURITY_FIXTURE/config/security.yml" \
    || fail "Security setup did not persist the HARD role-deletion mode"
if security_setup_input 'HARD' 'BOTH' \
        | (cd "$SECURITY_FIXTURE" && bash scripts/security-setup.sh) \
            >"$TEMP_DIR/security-setup-mfa-recovery.log" 2>&1; then
    :
else
    cat "$TEMP_DIR/security-setup-mfa-recovery.log" >&2
    fail "Security setup failed with both MFA recovery modes enabled"
fi
grep -Fq '      recovery-mode: BOTH' "$SECURITY_FIXTURE/config/security.yml" \
    || fail "Security setup did not persist the MFA recovery mode"
cp "$SECURITY_FIXTURE/config/security.yml" "$TEMP_DIR/security-before-invalid-mode.yml"
if security_setup_input 'PURGE' \
        | (cd "$SECURITY_FIXTURE" && bash scripts/security-setup.sh) \
            >"$TEMP_DIR/security-setup-invalid.log" 2>&1; then
    fail "Security setup accepted an invalid role-deletion mode"
fi
grep -Fq 'Role deletion mode must be SOFT or HARD.' \
    "$TEMP_DIR/security-setup-invalid.log" \
    || fail "Security setup did not explain the invalid role-deletion mode"
assert_file_equals "$TEMP_DIR/security-before-invalid-mode.yml" \
    "$SECURITY_FIXTURE/config/security.yml"
if security_setup_input 'HARD' 'INVALID' \
        | (cd "$SECURITY_FIXTURE" && bash scripts/security-setup.sh) \
            >"$TEMP_DIR/security-setup-invalid-mfa-recovery.log" 2>&1; then
    fail "Security setup accepted an invalid MFA recovery mode"
fi
grep -Fq 'MFA recovery mode must be DISABLED, ADMIN_ASSISTED, EMAIL_LINK, or BOTH.' \
    "$TEMP_DIR/security-setup-invalid-mfa-recovery.log" \
    || fail "Security setup did not explain the invalid MFA recovery mode"
assert_file_equals "$TEMP_DIR/security-before-invalid-mode.yml" \
    "$SECURITY_FIXTURE/config/security.yml"

setup_input() {
    local password=$1 replace=$2
    printf 'n\nn\nn\n\n\n\n\n\n%s\n\n\n\n%s\n' "$password" "$replace"
}

if setup_input 'initial-secret' 'n' \
        | PATH="$FIXTURE/bin:$PATH" bash "$FIXTURE/scripts/setup.sh" \
            >"$TEMP_DIR/setup-cancel.log" 2>&1; then
    :
else
    fail "Initial setup cancellation unexpectedly failed"
fi
assert_file_equals "$TEMP_DIR/application-before-cancel.yml" "$FIXTURE/config/application.yml"

special_password="p'\$#:\\word"
if setup_input "$special_password" 'y' \
        | PATH="$FIXTURE/bin:$PATH" bash "$FIXTURE/scripts/setup.sh" \
            >"$TEMP_DIR/setup-write.log" 2>&1; then
    :
else
    fail "Initial setup with quoted password failed"
fi
grep -Fq "    password: 'p''\$#:\\word'" "$FIXTURE/config/application.yml" \
    || fail "Password was not safely YAML-quoted"
assert_file_equals "$TEMP_DIR/tls-before-setup.yml" "$FIXTURE/config/tls.yml"
assert_file_equals "$TEMP_DIR/security-before-setup.yml" "$FIXTURE/config/security.yml"
if grep -Fq '    mfa:' "$FIXTURE/config/application.yml"; then
    fail "MFA configuration was generated while auth-api was disabled"
fi

setup_with_auth_profile() {
    local profile=$1
    printf 'y\n%s\ny\nn\n\nn\n\n\n\n\ninitial-secret\n\n\n\nadmin@example.com\nadmin-password-123\nadmin-password-123\n\n\nsmtp-user\nsmtp-secret\n\nY\n' \
        "$profile"
}

if setup_with_auth_profile 'standard' \
        | PATH="$FIXTURE/bin:$PATH" bash "$FIXTURE/scripts/setup.sh" \
            >"$TEMP_DIR/setup-auth-standard.log" 2>&1; then
    :
else
    cat "$TEMP_DIR/setup-auth-standard.log" >&2
    fail "Initial setup with the standard MFA profile failed"
fi
grep -Fq '    auth-api: true' "$FIXTURE/config/application.yml" \
    || fail "Auth API was not enabled in the standard MFA configuration"
grep -Fq '      profile: STANDARD' "$FIXTURE/config/application.yml" \
    || fail "Standard MFA profile was not generated"
grep -Fq '      default-method: EMAIL_OTP' "$FIXTURE/config/application.yml" \
    || fail "Email OTP was not selected as the standard default MFA method"
grep -Fq '      required: false' "$FIXTURE/config/application.yml" \
    || fail "Standard MFA policy did not preserve optional MFA"
grep -Fq '      private-key-location: file:./config/security/jwt-private.pem' \
    "$FIXTURE/config/application.yml" \
    || fail "RSA JWT private key location was not configured"
grep -Eq "      internal-hmac-key: '[A-Za-z0-9+/=]+'" \
    "$FIXTURE/config/application.yml" \
    || fail "Internal HMAC key was not configured"
[[ -f "$FIXTURE/config/security/jwt-private.pem" \
        && -f "$FIXTURE/config/security/jwt-public.pem" \
        && -f "$FIXTURE/config/security/jwt-key-id" ]] \
    || fail "JWT RSA key pair and key id were not generated"
[[ "$(stat -c '%a' "$FIXTURE/config/security/jwt-private.pem" 2>/dev/null \
        || stat -f '%Lp' "$FIXTURE/config/security/jwt-private.pem")" == 600 ]] \
    || fail "JWT private key permissions are not restricted to the owner"
openssl pkey -in "$FIXTURE/config/security/jwt-private.pem" -check -noout \
    >/dev/null 2>&1 || fail "Generated JWT private key is invalid"

if setup_with_auth_profile 'phishing-resistant' \
        | PATH="$FIXTURE/bin:$PATH" bash "$FIXTURE/scripts/setup.sh" \
            >"$TEMP_DIR/setup-auth-phishing-resistant.log" 2>&1; then
    :
else
    cat "$TEMP_DIR/setup-auth-phishing-resistant.log" >&2
    fail "Initial setup with the phishing-resistant MFA profile failed"
fi
grep -Fq '      profile: PHISHING_RESISTANT' "$FIXTURE/config/application.yml" \
    || fail "Phishing-resistant MFA profile was not generated"
grep -Fq '      required: true' "$FIXTURE/config/application.yml" \
    || fail "Phishing-resistant profile did not require MFA"
grep -Fq '      default-method: WEBAUTHN' "$FIXTURE/config/application.yml" \
    || fail "WebAuthn was not selected as the phishing-resistant default"
if grep -Fq '        - EMAIL_OTP' "$FIXTURE/config/application.yml"; then
    fail "Email OTP was included in the phishing-resistant allowed methods"
fi

if printf 'https://auth.example.test\ninventory-api\nexternal_user_id=sub\nservice_name=client_id\n' \
        | bash "$FIXTURE/scripts/jwt-setup.sh" \
            >"$TEMP_DIR/jwt-setup.log" 2>&1; then
    :
else
    cat "$TEMP_DIR/jwt-setup.log" >&2
    fail "JWT setup failed with generated signing keys"
fi
grep -Fq 'optional:file:./config/jwt.yml' "$FIXTURE/config/application.yml" \
    || fail "JWT setup did not import its runtime configuration"
grep -Fq "issuer: 'https://auth.example.test'" "$FIXTURE/config/jwt.yml" \
    || fail "JWT setup did not persist the configured issuer"
grep -Fq "audience: 'inventory-api'" "$FIXTURE/config/jwt.yml" \
    || fail "JWT setup did not persist the configured audience"
grep -Eq "internal-hmac-key: '[A-Za-z0-9+/]+='" \
    "$FIXTURE/config/jwt.yml" \
    || fail "JWT setup did not preserve the internal HMAC key"
grep -Fq 'user-claim-mappings:' "$FIXTURE/config/jwt.yml" \
    || fail "JWT setup did not configure user token claim aliases"
grep -Fq 'external_user_id: sub' "$FIXTURE/config/jwt.yml" \
    || fail "JWT setup did not persist the configured user claim alias"
grep -Fq 'service_name: client_id' "$FIXTURE/config/jwt.yml" \
    || fail "JWT setup did not persist the configured service claim alias"

cat > "$FIXTURE/config/application.yml" <<'EOF'
spring:
  config:
    import: optional:file:./config/database.yml , optional:file:./config/tls.yml
EOF
(
    . "$FIXTURE/scripts/configuration-support.sh"
    ensure_runtime_config_imports "$FIXTURE/config/application.yml" \
        optional:file:./config/tls.yml optional:file:./config/mtls.yml
    ensure_runtime_config_imports "$FIXTURE/config/application.yml" \
        optional:file:./config/tls.yml optional:file:./config/mtls.yml
)
[[ "$(grep -o 'optional:file:./config/tls.yml' "$FIXTURE/config/application.yml" | wc -l | tr -d ' ')" == 1 ]] \
    || fail "Existing import was duplicated"
[[ "$(grep -o 'optional:file:./config/mtls.yml' "$FIXTURE/config/application.yml" | wc -l | tr -d ' ')" == 1 ]] \
    || fail "Repeated import update was not idempotent"

cat > "$FIXTURE/config/application.yml" <<'EOF'
spring:
  config:
    import:
      - optional:file:./config/database.yml
EOF
cp "$FIXTURE/config/application.yml" "$TEMP_DIR/malformed-before.yml"
if (
    . "$FIXTURE/scripts/configuration-support.sh"
    ensure_runtime_config_imports "$FIXTURE/config/application.yml" \
        optional:file:./config/tls.yml
) >"$TEMP_DIR/malformed.log" 2>&1; then
    fail "Malformed YAML import format was accepted"
fi
assert_file_equals "$TEMP_DIR/malformed-before.yml" "$FIXTURE/config/application.yml"

cat > "$FIXTURE/bin/mv" <<'EOF'
#!/usr/bin/env bash
exit 1
EOF
chmod +x "$FIXTURE/bin/mv"
printf 'original config\n' > "$TEMP_DIR/atomic-target.yml"
printf 'replacement config\n' > "$TEMP_DIR/atomic-temp.yml"
if (
    export PATH="$FIXTURE/bin:$PATH"
    . "$FIXTURE/scripts/configuration-support.sh"
    commit_runtime_config "$TEMP_DIR/atomic-temp.yml" "$TEMP_DIR/atomic-target.yml"
) >"$TEMP_DIR/write-failure.log" 2>&1; then
    fail "Simulated atomic config write failure was accepted"
fi
[[ "$(cat "$TEMP_DIR/atomic-target.yml")" == 'original config' ]] \
    || fail "Original configuration changed after failed write"
[[ ! -e "$TEMP_DIR/atomic-temp.yml" ]] || fail "Temporary file was not cleaned after failed write"

cat > "$FIXTURE/config/application.yml" <<'EOF'
spring:
  config:
    import: optional:file:./config/database.yml,optional:file:./config/tls.yml,optional:file:./config/mtls.yml
EOF
cat > "$FIXTURE/config/database.yml" <<'EOF'
Database module sentinel
EOF
cat > "$FIXTURE/config/tls.yml" <<'EOF'
server:
  ssl:
    enabled: true
    key-store: file:./config/test.p12
EOF
cat > "$FIXTURE/config/mtls.yml" <<'EOF'
server:
  ssl:
    client-auth: need
EOF
cp "$FIXTURE/config/tls.yml" "$TEMP_DIR/tls-before-disable.yml"
cp "$FIXTURE/config/mtls.yml" "$TEMP_DIR/mtls-before-disable.yml"
cp "$FIXTURE/config/application.yml" "$TEMP_DIR/application-before-disable.yml"
if printf 'y\nn\n' | bash "$FIXTURE/scripts/tls-setup.sh" \
        >"$TEMP_DIR/tls-disable.log" 2>&1; then
    fail "TLS was disabled while required mTLS remained configured"
fi
assert_file_equals "$TEMP_DIR/tls-before-disable.yml" "$FIXTURE/config/tls.yml"
assert_file_equals "$TEMP_DIR/mtls-before-disable.yml" "$FIXTURE/config/mtls.yml"
assert_file_equals "$TEMP_DIR/application-before-disable.yml" "$FIXTURE/config/application.yml"

cat > "$FIXTURE/config/tls.yml" <<'EOF'
server:
  ssl:
    enabled: false
EOF
cp "$FIXTURE/config/application.yml" "$TEMP_DIR/application-before-mtls.yml"
cp "$FIXTURE/config/mtls.yml" "$TEMP_DIR/mtls-before-enable.yml"
if printf 'y\ny\n' | bash "$FIXTURE/scripts/mtls-setup.sh" \
        >"$TEMP_DIR/mtls-enable.log" 2>&1; then
    fail "mTLS was enabled while TLS was disabled"
fi
assert_file_equals "$TEMP_DIR/mtls-before-enable.yml" "$FIXTURE/config/mtls.yml"
assert_file_equals "$TEMP_DIR/application-before-mtls.yml" "$FIXTURE/config/application.yml"

cat > "$FIXTURE/config/mtls.yml" <<'EOF'
server:
  ssl:
    client-auth: none
EOF
cat > "$FIXTURE/config/tls.yml" <<'EOF'
server:
  ssl:
    enabled: true
    key-store: file:./config/test.p12
EOF
cp "$FIXTURE/config/application.yml" "$TEMP_DIR/application-before-valid-toggle.yml"
cp "$FIXTURE/config/database.yml" "$TEMP_DIR/database-before-valid-toggle.yml"
cp "$FIXTURE/config/security.yml" "$TEMP_DIR/security-before-valid-toggle.yml"
if printf 'y\nn\n' | bash "$FIXTURE/scripts/tls-setup.sh" \
        >"$TEMP_DIR/tls-valid-disable.log" 2>&1; then
    :
else
    fail "TLS toggle to disabled failed with mTLS disabled"
fi
grep -Fq 'enabled: false' "$FIXTURE/config/tls.yml" \
    || fail "TLS toggle did not write the disabled setting"
assert_file_equals "$TEMP_DIR/application-before-valid-toggle.yml" "$FIXTURE/config/application.yml"
assert_file_equals "$TEMP_DIR/database-before-valid-toggle.yml" "$FIXTURE/config/database.yml"
assert_file_equals "$TEMP_DIR/security-before-valid-toggle.yml" "$FIXTURE/config/security.yml"

INSTALL_FIXTURE="$TEMP_DIR/install-existing-env"
mkdir -p "$INSTALL_FIXTURE/scripts" "$INSTALL_FIXTURE/bin"
cp "$ROOT_DIR/scripts/install.sh" "$INSTALL_FIXTURE/scripts/"
cat > "$INSTALL_FIXTURE/.env" <<'EOF'
POSTGRES_USER=test
POSTGRES_PASSWORD=test
POSTGRES_DB=test
POSTGRES_PORT=15432
REDIS_PASSWORD=test
REDIS_PORT=16379
EOF
cat > "$INSTALL_FIXTURE/bin/nc" <<'EOF'
#!/usr/bin/env bash
port=
for argument in "$@"; do
    port=$argument
done
[[ "$port" == "15432" ]]
EOF
cat > "$INSTALL_FIXTURE/bin/docker" <<'EOF'
#!/usr/bin/env bash
printf '%s\n' "$*" >> "$DOCKER_CALLS"
exit 1
EOF
cat > "$INSTALL_FIXTURE/bin/open" <<'EOF'
#!/usr/bin/env bash
touch "$OPEN_CALLED"
EOF
chmod +x "$INSTALL_FIXTURE/bin/nc" "$INSTALL_FIXTURE/bin/docker" \
    "$INSTALL_FIXTURE/bin/open"
if PATH="$INSTALL_FIXTURE/bin:$PATH" \
        DOCKER_CALLS="$TEMP_DIR/install-docker-calls.log" \
        OPEN_CALLED="$TEMP_DIR/install-open-called" \
        bash "$INSTALL_FIXTURE/scripts/install.sh" \
            >"$TEMP_DIR/install-port-conflict.log" 2>&1; then
    fail "Install continued despite an occupied configured PostgreSQL port"
fi
grep -Fq 'Local port 15432 is already in use.' \
    "$TEMP_DIR/install-port-conflict.log" \
    || fail "Install did not report the configured port conflict"
[[ ! -e "$TEMP_DIR/install-open-called" ]] \
    || fail "Docker Desktop was started before the port conflict was reported"
[[ ! -e "$INSTALL_FIXTURE/config/application.yml" ]] \
    || fail "Install wrote runtime configuration before reporting the port conflict"

create_mocked_install_fixture() {
    local fixture=$1
    mkdir -p "$fixture/scripts" "$fixture/bin"
    cp "$ROOT_DIR/scripts/install.sh" \
        "$ROOT_DIR/scripts/docker-compose.sh" \
        "$ROOT_DIR/scripts/seed-password-policy-samples.sh" \
        "$fixture/scripts/"
    cp -R "$ROOT_DIR/scripts/password-policy-samples" "$fixture/scripts/"

    cat > "$fixture/bin/nc" <<'EOF'
#!/usr/bin/env bash
exit 1
EOF
    cat > "$fixture/bin/docker" <<'EOF'
#!/usr/bin/env bash
printf '%s\n' "$*" >> "$DOCKER_CALLS"
if [[ "$1" == "info" ]]; then
    exit 0
fi
exit 0
EOF
    cat > "$fixture/bin/java" <<'EOF'
#!/usr/bin/env bash
printf '%s\n' 'openjdk version "25.0.5"' >&2
EOF
    cat > "$fixture/bin/javac" <<'EOF'
#!/usr/bin/env bash
exit 0
EOF
    chmod +x "$fixture/bin/nc" "$fixture/bin/docker" \
        "$fixture/bin/java" "$fixture/bin/javac"
}

INSTALL_SUCCESS_FIXTURE="$TEMP_DIR/install-success"
create_mocked_install_fixture "$INSTALL_SUCCESS_FIXTURE"
smtp_password="smtp-p'\$#:\\word"
if printf '%s\n' '' '' 'admin@example.test' 'admin-password-123' \
        'admin-password-123' '' '' '' '' '' '' 'smtp-user@example.test' \
        "$smtp_password" \
        | (
            cd "$INSTALL_SUCCESS_FIXTURE"
            PATH="$INSTALL_SUCCESS_FIXTURE/bin:$PATH" \
                DOCKER_CALLS="$TEMP_DIR/install-success-docker-calls.log" \
                bash scripts/install.sh
        ) >"$TEMP_DIR/install-success.log" 2>&1; then
    :
else
    fail "Install failed with valid SMTP credentials"
fi
grep -Fq "    username: 'smtp-user@example.test'" \
    "$INSTALL_SUCCESS_FIXTURE/config/application.yml" \
    || fail "Install did not write the SMTP username"
grep -Fq "    password: 'smtp-p''\$#:\\word'" \
    "$INSTALL_SUCCESS_FIXTURE/config/application.yml" \
    || fail "Install did not safely YAML-quote the SMTP App Password"
if grep -Eq 'SMTP_(USERNAME|APP_PASSWORD)' \
        "$INSTALL_SUCCESS_FIXTURE/config/application.yml"; then
    fail "Install left unresolved SMTP credential placeholders"
fi
if grep -Fq "$smtp_password" "$TEMP_DIR/install-success.log"; then
    fail "Install echoed the SMTP App Password"
fi
[[ "$(stat -c '%a' "$INSTALL_SUCCESS_FIXTURE/config/application.yml" 2>/dev/null \
        || stat -f '%Lp' "$INSTALL_SUCCESS_FIXTURE/config/application.yml")" == 600 ]] \
    || fail "Generated application config permissions are not restricted to the owner"
grep -Fq 'compose up -d --wait --wait-timeout 120' \
    "$TEMP_DIR/install-success-docker-calls.log" \
    || fail "Install did not start the Docker Compose services"

INSTALL_MISSING_FIXTURE="$TEMP_DIR/install-missing-smtp"
create_mocked_install_fixture "$INSTALL_MISSING_FIXTURE"
if printf '%s\n' '' '' 'admin@example.test' 'admin-password-123' \
        'admin-password-123' '' '' '' '' '' '' '' '' \
        | (
            cd "$INSTALL_MISSING_FIXTURE"
            PATH="$INSTALL_MISSING_FIXTURE/bin:$PATH" \
                DOCKER_CALLS="$TEMP_DIR/install-missing-docker-calls.log" \
                bash scripts/install.sh
        ) >"$TEMP_DIR/install-missing-smtp.log" 2>&1; then
    fail "Install accepted missing SMTP credentials"
fi
grep -Fq 'SMTP username is required' "$TEMP_DIR/install-missing-smtp.log" \
    || fail "Install did not explain that SMTP credentials are required"
[[ ! -e "$INSTALL_MISSING_FIXTURE/config/application.yml" ]] \
    || fail "Install wrote application config with missing SMTP credentials"
if grep -Fq 'compose up' "$TEMP_DIR/install-missing-docker-calls.log"; then
    fail "Install started services with missing SMTP credentials"
fi

printf '%s\n' "Setup and install script regression tests passed."
