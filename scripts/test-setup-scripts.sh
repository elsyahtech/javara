#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TEMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TEMP_DIR"' EXIT

fail() {
    printf 'FAIL: %s\n' "$1" >&2
    exit 1
}

source "$ROOT_DIR/scripts/os-prerequisites.sh"

[[ "$(detect_install_platform Darwin "" "" "")" == "macos" ]] \
    || fail "macOS was not detected"
[[ "$(detect_install_platform Linux debian "" 13)" == "debian" ]] \
    || fail "Debian was not detected"
[[ "$(detect_install_platform Linux ubuntu debian 24.04)" == "ubuntu" ]] \
    || fail "Ubuntu LTS was not detected"
[[ "$(detect_install_platform Linux UBUNTU debian 24.04.1)" == "ubuntu" ]] \
    || fail "Ubuntu ID/version metadata was not normalized"
[[ "$(detect_install_platform Linux linuxmint "ubuntu debian" 22)" == "linuxmint" ]] \
    || fail "Linux Mint was not detected"
[[ "$(detect_install_platform Linux LINUXMINT "  Ubuntu   Debian  " 22)" == "linuxmint" ]] \
    || fail "Linux Mint ID_LIKE tokens were not normalized"

if detect_install_platform Linux ubuntu debian 24.10 \
        >"$TEMP_DIR/ubuntu-non-lts.log" 2>&1; then
    fail "Automatic installation was allowed on a non-LTS Ubuntu release"
fi
grep -Fq 'only on Ubuntu LTS releases' "$TEMP_DIR/ubuntu-non-lts.log" \
    || fail "Non-LTS Ubuntu was not rejected with a clear message"

if detect_install_platform Linux fedora fedora 42 \
        >"$TEMP_DIR/fedora-unsupported.log" 2>&1; then
    fail "Automatic installation was allowed on Fedora before its support phase"
fi
grep -Fq 'not configured for Linux distribution "fedora"' "$TEMP_DIR/fedora-unsupported.log" \
    || fail "Unsupported Linux distribution was not explained"

OS_PREREQUISITES_BIN="$TEMP_DIR/os-prerequisites-bin"
mkdir -p "$OS_PREREQUISITES_BIN"
cat > "$OS_PREREQUISITES_BIN/apt-get" <<'EOF'
#!/usr/bin/env bash
printf '%s\n' "$*" >> "$APT_CALLS"
[[ "$1" != "install" ]]
EOF
cat > "$OS_PREREQUISITES_BIN/apt-cache" <<'EOF'
#!/usr/bin/env bash
package=$2
candidate='(none)'
case "$APT_CACHE_MODE:$package" in
    preferred:docker.io|no-jdk:docker.io)
        candidate='1.0'
        ;;
    preferred:docker-compose-v2|no-jdk:docker-compose-v2)
        candidate='2.0'
        ;;
    legacy:docker-ce)
        candidate='1.0'
        ;;
    legacy:docker-compose-plugin)
        candidate='2.0'
        ;;
    preferred:openjdk-25-jdk-headless)
        candidate='25.0'
        ;;
    legacy:openjdk-25-jdk)
        candidate='25.0'
        ;;
esac
printf '  Candidate: %s\n' "$candidate"
EOF
chmod +x "$OS_PREREQUISITES_BIN/apt-get" "$OS_PREREQUISITES_BIN/apt-cache"
run_as_admin() {
    "$@"
}
if PATH="$OS_PREREQUISITES_BIN:$PATH" \
        APT_CALLS="$TEMP_DIR/apt-calls.log" \
        APT_CACHE_MODE=preferred \
        install_prerequisites_for_platform Linux debian "" 13 \
            >"$TEMP_DIR/apt-failure.log" 2>&1; then
    fail "Installer continued after APT failed"
fi
grep -Fq 'update' "$TEMP_DIR/apt-calls.log" \
    || fail "Installer did not attempt the package index update"
grep -Fq 'install -y docker.io docker-compose-v2 openjdk-25-jdk-headless' "$TEMP_DIR/apt-calls.log" \
    || fail "Installer did not request the supported prerequisites"

if PATH="$OS_PREREQUISITES_BIN:$PATH" \
        APT_CALLS="$TEMP_DIR/apt-calls.log" \
        APT_CACHE_MODE=legacy \
        install_prerequisites_for_platform Linux debian "" 13 \
            >"$TEMP_DIR/apt-legacy-packages.log" 2>&1; then
    fail "Installer continued after APT package installation failed"
fi
grep -Fq 'install -y docker-ce docker-compose-plugin openjdk-25-jdk' "$TEMP_DIR/apt-calls.log" \
    || fail "Installer did not fall back to alternate available APT package names"

: > "$TEMP_DIR/apt-calls.log"
if PATH="$OS_PREREQUISITES_BIN:$PATH" \
        APT_CALLS="$TEMP_DIR/apt-calls.log" \
        APT_CACHE_MODE=no-jdk \
        install_prerequisites_for_platform Linux debian "" 13 \
            >"$TEMP_DIR/apt-no-jdk.log" 2>&1; then
    fail "Installer attempted to install prerequisites without an available JDK 25 package"
fi
grep -Fq 'install a JDK 25+ manually' "$TEMP_DIR/apt-no-jdk.log" \
    || fail "Installer did not explain how to handle a missing JDK 25 APT package"
if grep -Fq 'install -y' "$TEMP_DIR/apt-calls.log"; then
    fail "Installer began package installation before confirming all APT packages were available"
fi

run_as_admin() {
    printf '%s\n' "mock privilege failure" >&2
    return 1
}
if install_prerequisites_for_platform Linux debian "" 13 \
        >"$TEMP_DIR/permission-failure.log" 2>&1; then
    fail "Installer continued after an administrator permission failure"
fi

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
    local deletion_mode=$1 recovery_mode=${2:-DISABLED} additional_count=${3:-0}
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
    printf '10\n1m\n%s\n' "$additional_count"
    if [[ "$additional_count" != 0 ]]; then
        printf 'public-api\nPOST\n/api/v1/public/token\n10\n1m\nfalse\n'
    fi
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
if security_setup_input 'SOFT' 'DISABLED' '1' \
        | (cd "$SECURITY_FIXTURE" && bash scripts/security-setup.sh) \
            >"$TEMP_DIR/security-setup-rate-limit-endpoint.log" 2>&1; then
    :
else
    cat "$TEMP_DIR/security-setup-rate-limit-endpoint.log" >&2
    fail "Security setup failed to register an additional pre-auth endpoint"
fi
grep -Fq "        - id: 'public-api'" "$SECURITY_FIXTURE/config/security.yml" \
    || {
        cat "$SECURITY_FIXTURE/config/security.yml" >&2
        fail "Security setup did not persist the additional rate-limit endpoint"
    }
grep -Fq "          path: '/api/v1/public/token'" "$SECURITY_FIXTURE/config/security.yml" \
    || fail "Security setup did not safely quote the additional endpoint path"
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

INSTALL_DECLINED="$TEMP_DIR/install-declined"
mkdir -p "$INSTALL_DECLINED/scripts" "$INSTALL_DECLINED/bin"
cp "$ROOT_DIR/scripts/install.sh" "$ROOT_DIR/scripts/os-prerequisites.sh" \
    "$ROOT_DIR/scripts/docker-compose.sh" "$ROOT_DIR/scripts/seed-password-policy-samples.sh" \
    "$INSTALL_DECLINED/scripts/"
cat > "$INSTALL_DECLINED/bin/uname" <<'EOF'
#!/usr/bin/env bash
printf '%s\n' "Darwin"
EOF
cat > "$INSTALL_DECLINED/bin/java" <<'EOF'
#!/usr/bin/env bash
printf '%s\n' 'openjdk version "17.0.1"' >&2
EOF
cat > "$INSTALL_DECLINED/bin/javac" <<'EOF'
#!/usr/bin/env bash
exit 0
EOF
cat > "$INSTALL_DECLINED/bin/docker" <<'EOF'
#!/usr/bin/env bash
exit 1
EOF
chmod +x "$INSTALL_DECLINED/bin/"*
if printf 'n\n' \
        | (
            cd "$INSTALL_DECLINED"
            JAVA_HOME= PATH="$INSTALL_DECLINED/bin:/usr/bin:/bin" \
                bash scripts/install.sh
        ) >"$TEMP_DIR/install-declined.log" 2>&1; then
    fail "Installer continued after prerequisite installation was declined"
fi
grep -Fq 'Missing prerequisites:' "$TEMP_DIR/install-declined.log" \
    || fail "Installer did not report the missing prerequisites"
grep -Fq 'No changes made.' "$TEMP_DIR/install-declined.log" \
    || fail "Installer did not confirm that declining left the system unchanged"
[[ ! -e "$INSTALL_DECLINED/config" && ! -e "$INSTALL_DECLINED/.env" ]] \
    || fail "Declining prerequisite installation changed project configuration"

INSTALL_MISSING_HELPER="$TEMP_DIR/install-missing-helper"
mkdir -p "$INSTALL_MISSING_HELPER/scripts"
cp "$ROOT_DIR/scripts/install.sh" "$ROOT_DIR/scripts/os-prerequisites.sh" \
    "$INSTALL_MISSING_HELPER/scripts/"
if (
        cd "$INSTALL_MISSING_HELPER"
        bash scripts/install.sh
    ) >"$TEMP_DIR/install-missing-helper.log" 2>&1; then
    fail "Installer continued without its Docker Compose helper"
fi
grep -Fq 'Required installer helper is missing or unreadable: scripts/docker-compose.sh' \
    "$TEMP_DIR/install-missing-helper.log" \
    || fail "Installer did not identify its missing Docker Compose helper"

INSTALL_NO_TTY="$TEMP_DIR/install-no-tty"
mkdir -p "$INSTALL_NO_TTY/scripts" "$INSTALL_NO_TTY/bin"
cp "$ROOT_DIR/scripts/install.sh" "$ROOT_DIR/scripts/os-prerequisites.sh" \
    "$ROOT_DIR/scripts/docker-compose.sh" "$ROOT_DIR/scripts/seed-password-policy-samples.sh" \
    "$INSTALL_NO_TTY/scripts/"
cp -R "$ROOT_DIR/scripts/password-policy-samples" "$INSTALL_NO_TTY/scripts/"
cat > "$INSTALL_NO_TTY/bin/uname" <<'EOF'
#!/usr/bin/env bash
printf '%s\n' "Linux"
EOF
cat > "$INSTALL_NO_TTY/bin/java" <<'EOF'
#!/usr/bin/env bash
printf '%s\n' 'openjdk version "25.0.1"' >&2
EOF
cat > "$INSTALL_NO_TTY/bin/javac" <<'EOF'
#!/usr/bin/env bash
exit 0
EOF
cat > "$INSTALL_NO_TTY/bin/docker" <<'EOF'
#!/usr/bin/env bash
if [[ "$1" == "compose" && "$2" == "version" ]]; then
    printf '%s\n' "Docker Compose version v2.35.0"
    exit 0
fi
exit 1
EOF
cat > "$INSTALL_NO_TTY/bin/systemctl" <<'EOF'
#!/usr/bin/env bash
[[ "$1" == "show-environment" ]]
EOF
cat > "$INSTALL_NO_TTY/bin/sudo" <<'EOF'
#!/usr/bin/env bash
printf '%s\n' "$*" >> "$SUDO_CALLS"
exit 1
EOF
chmod +x "$INSTALL_NO_TTY/bin/"*
if printf '%s\n' '' '' '' '' '' '' 'admin@example.test' \
        'admin-password-123' 'admin-password-123' \
        'smtp.example.test' '' 'smtp-user@example.test' \
        'smtp-password' 'no-reply@example.test' \
        | (
            cd "$INSTALL_NO_TTY"
            JAVA_HOME= \
                PATH="$INSTALL_NO_TTY/bin:/usr/bin:/bin" \
                SUDO_CALLS="$TEMP_DIR/install-no-tty-sudo-calls.log" \
                bash scripts/install.sh
        ) >"$TEMP_DIR/install-no-tty.log" 2>&1; then
    fail "Installer continued without sudo authentication or an interactive terminal"
fi
grep -Fq 'no interactive terminal is available' "$TEMP_DIR/install-no-tty.log" \
    || fail "Installer did not explain its non-interactive sudo failure"
grep -Fxq -- '-n -v' "$TEMP_DIR/install-no-tty-sudo-calls.log" \
    || fail "Installer did not check cached sudo credentials non-interactively"
if grep -Fxq -- '-v' "$TEMP_DIR/install-no-tty-sudo-calls.log"; then
    fail "Installer attempted interactive sudo authentication without a TTY"
fi

INSTALL_ACCEPTED="$TEMP_DIR/install-accepted"
mkdir -p "$INSTALL_ACCEPTED/scripts" "$INSTALL_ACCEPTED/bin"
cp "$ROOT_DIR/scripts/install.sh" "$ROOT_DIR/scripts/os-prerequisites.sh" \
    "$ROOT_DIR/scripts/docker-compose.sh" "$ROOT_DIR/scripts/seed-password-policy-samples.sh" \
    "$INSTALL_ACCEPTED/scripts/"
cp -R "$ROOT_DIR/scripts/password-policy-samples" "$INSTALL_ACCEPTED/scripts/"
cat > "$INSTALL_ACCEPTED/bin/uname" <<'EOF'
#!/usr/bin/env bash
printf '%s\n' "Darwin"
EOF
cat > "$INSTALL_ACCEPTED/bin/java" <<'EOF'
#!/usr/bin/env bash
printf '%s\n' 'openjdk version "17.0.1"' >&2
EOF
cat > "$INSTALL_ACCEPTED/bin/javac" <<'EOF'
#!/usr/bin/env bash
exit 0
EOF
cat > "$INSTALL_ACCEPTED/bin/docker" <<'EOF'
#!/usr/bin/env bash
printf '%s\n' "$*" >> "$DOCKER_CALLS"
if [[ "$1" == "compose" && "$2" == "version" && -e "$DOCKER_INSTALLED" ]]; then
    printf '%s\n' "Docker Compose version v2.35.0"
    exit 0
fi
if [[ "$1" == "info" && -e "$DOCKER_READY" ]]; then
    exit 0
fi
if [[ "$1" == "compose" && "$2" == "up" && -e "$DOCKER_READY" ]]; then
    exit 0
fi
exit 1
EOF
cat > "$INSTALL_ACCEPTED/bin/brew" <<'EOF'
#!/usr/bin/env bash
if [[ "$1" == "--prefix" ]]; then
    printf '%s\n' "$BREW_PREFIX"
    exit 0
fi
printf '%s\n' "$*" >> "$BREW_CALLS"
if [[ "$1" == "install" && "$2" == "openjdk@25" ]]; then
    java_home="$BREW_PREFIX/libexec/openjdk.jdk/Contents/Home"
    mkdir -p "$java_home/bin"
    cat > "$java_home/bin/java" <<'JAVA'
#!/usr/bin/env bash
printf '%s\n' 'openjdk version "25.0.1"' >&2
JAVA
    cat > "$java_home/bin/javac" <<'JAVAC'
#!/usr/bin/env bash
exit 0
JAVAC
    chmod +x "$java_home/bin/java" "$java_home/bin/javac"
elif [[ "$1" == "install" && "$2" == "--cask" && "$3" == "docker" ]]; then
    touch "$DOCKER_INSTALLED"
fi
EOF
cat > "$INSTALL_ACCEPTED/bin/open" <<'EOF'
#!/usr/bin/env bash
printf '%s\n' "$*" >> "$OPEN_CALLS"
touch "$DOCKER_READY"
EOF
chmod +x "$INSTALL_ACCEPTED/bin/"*
smtp_password="smtp-p'\$#:\\word"
smtp_yaml_password="$(printf '%s' "$smtp_password" | sed "s/'/''/g")"
if printf '%s\n' 'y' '' '[::]' '' '' 'single' '' 'admin@example.test' \
        'admin-password-123' 'admin-password-123' \
        'smtp.example.test' '' 'smtp-user@example.test' \
        "$smtp_password" 'no-reply@example.test' \
        | (
            cd "$INSTALL_ACCEPTED"
            JAVA_HOME= \
                PATH="$INSTALL_ACCEPTED/bin:/usr/bin:/bin" \
                BREW_PREFIX="$INSTALL_ACCEPTED/brew" \
                BREW_CALLS="$TEMP_DIR/brew-calls.log" \
                DOCKER_CALLS="$TEMP_DIR/accepted-docker-calls.log" \
                DOCKER_READY="$TEMP_DIR/docker-ready" \
                DOCKER_INSTALLED="$TEMP_DIR/docker-installed" \
                OPEN_CALLS="$TEMP_DIR/open-calls.log" \
                bash scripts/install.sh
        ) >"$TEMP_DIR/install-accepted.log" 2>&1; then
    :
else
    fail "Installer did not complete mocked prerequisite installation"
fi
grep -Fq 'install openjdk@25' "$TEMP_DIR/brew-calls.log" \
    || fail "Installer did not offer JDK installation through Homebrew"
grep -Fq 'install --cask docker' "$TEMP_DIR/brew-calls.log" \
    || fail "Installer did not offer Docker installation through Homebrew"
grep -Fq -- '-a Docker' "$TEMP_DIR/open-calls.log" \
    || fail "Installer did not start Docker Desktop before starting services"
grep -Fq 'compose up -d --wait --wait-timeout 120' "$TEMP_DIR/accepted-docker-calls.log" \
    || fail "Installer did not start PostgreSQL and Redis and wait for healthchecks"
if grep -Eq 'compose (down|rm)|volume rm' "$TEMP_DIR/accepted-docker-calls.log"; then
    fail "Installer removed or reset an existing Docker volume"
fi
[[ -f "$INSTALL_ACCEPTED/.env" && -f "$INSTALL_ACCEPTED/config/application.yml" ]] \
    || fail "Installer did not generate local environment and application configuration"
grep -Fq 'mode: SINGLE' "$INSTALL_ACCEPTED/config/modules/tenancy.yml" \
    || fail "Installer did not use SINGLE tenancy as the default"
grep -Fq 'algorithm: BCRYPT' "$INSTALL_ACCEPTED/config/modules/security.yml" \
    || fail "Installer did not use BCRYPT as the default password hash algorithm"
grep -Fq '    password:' "$INSTALL_ACCEPTED/config/modules/security.yml" \
    || fail "Installer did not nest password hashing under app.security"
grep -Fq '    bootstrap-admin:' "$INSTALL_ACCEPTED/config/modules/security.yml" \
    || fail "Installer did not keep Bootstrap Admin alongside password hashing"
grep -Fq '        - id: account-login' "$INSTALL_ACCEPTED/config/modules/security.yml" \
    || fail "Installer did not seed the default login rate-limit endpoint"
grep -Eq "key-hmac-secret: '[0-9a-f]{64}'" "$INSTALL_ACCEPTED/config/modules/security.yml" \
    || fail "Installer did not generate a private rate-limit HMAC secret"
grep -Fq "address: '::'" "$INSTALL_ACCEPTED/config/modules/server.yml" \
    || fail "Installer did not normalize and accept a bracketed IPv6 bind address"
grep -Fq "password: '$smtp_yaml_password'" "$INSTALL_ACCEPTED/config/modules/smtp.yml" \
    || fail "Installer did not safely quote the SMTP password"
if grep -Fq '    enabled:' "$INSTALL_ACCEPTED/config/modules/smtp.yml"; then
    fail "Installer wrote a removed SMTP enable/disable toggle"
fi
if grep -Fq "$smtp_password" "$TEMP_DIR/install-accepted.log"; then
    fail "Installer echoed the SMTP password"
fi
postgres_password="$(sed -n 's/^POSTGRES_PASSWORD=//p' "$INSTALL_ACCEPTED/.env")"
redis_password="$(sed -n 's/^REDIS_PASSWORD=//p' "$INSTALL_ACCEPTED/.env")"
if grep -Fq "$postgres_password" "$TEMP_DIR/install-accepted.log" \
        || grep -Fq "$redis_password" "$TEMP_DIR/install-accepted.log"; then
    fail "Installer echoed a local service credential"
fi
[[ "$postgres_password" =~ ^[0-9a-f]{64}$ && "$redis_password" =~ ^[0-9a-f]{64}$ ]] \
    || fail "Local service credentials are not generated as strong random values"
[[ "$postgres_password" != "$redis_password" ]] \
    || fail "PostgreSQL and Redis credentials were not generated independently"
grep -Fq "password: '$postgres_password'" "$INSTALL_ACCEPTED/config/modules/database.yml" \
    || fail "Generated PostgreSQL configuration does not match the local environment"
grep -Fq "password: '$redis_password'" "$INSTALL_ACCEPTED/config/modules/redis.yml" \
    || fail "Generated Redis configuration does not match the local environment"
grep -Fq '"127.0.0.1:${POSTGRES_PORT:-5432}:5432"' "$ROOT_DIR/compose.yaml" \
    || fail "PostgreSQL is not restricted to the loopback interface"
grep -Fq '"127.0.0.1:${REDIS_PORT:-6379}:6379"' "$ROOT_DIR/compose.yaml" \
    || fail "Redis is not restricted to the loopback interface"
grep -Fq 'healthcheck:' "$ROOT_DIR/compose.yaml" \
    || fail "Local services do not define readiness healthchecks"
grep -Fq 'test: ["CMD-SHELL", "redis-cli --no-auth-warning -a \"$${REDIS_PASSWORD}\" ping"]' \
    "$ROOT_DIR/compose.yaml" \
    || fail "Redis healthcheck does not expand its password inside a shell"
if sed -n '/^  redis:/,/^volumes:/p' "$ROOT_DIR/compose.yaml" \
        | grep -Eq '^[[:space:]]+volumes:|appendonly'; then
    fail "Redis gained persistence despite the selected ephemeral-cache policy"
fi
config_mode="$(stat -c '%a' "$INSTALL_ACCEPTED/config" 2>/dev/null \
    || stat -f '%Lp' "$INSTALL_ACCEPTED/config")"
env_mode="$(stat -c '%a' "$INSTALL_ACCEPTED/.env" 2>/dev/null \
    || stat -f '%Lp' "$INSTALL_ACCEPTED/.env")"
smtp_mode="$(stat -c '%a' "$INSTALL_ACCEPTED/config/modules/smtp.yml" 2>/dev/null \
    || stat -f '%Lp' "$INSTALL_ACCEPTED/config/modules/smtp.yml")"
security_mode="$(stat -c '%a' "$INSTALL_ACCEPTED/config/security" 2>/dev/null \
    || stat -f '%Lp' "$INSTALL_ACCEPTED/config/security")"
[[ "$config_mode" == 700 && "$env_mode" == 600 \
    && "$smtp_mode" == 600 && "$security_mode" == 700 ]] \
    || fail "Installer did not protect generated secrets with restrictive file permissions"

INSTALL_ARGON2="$TEMP_DIR/install-argon2"
mkdir -p "$INSTALL_ARGON2"
cp -R "$INSTALL_ACCEPTED/scripts" "$INSTALL_ARGON2/"
cp -R "$INSTALL_ACCEPTED/bin" "$INSTALL_ARGON2/"
long_password="$(printf '%073d' 0 | tr '0' 'a')"
if printf '%s\n' '' '' '' '' '' 'argon2' 'admin@example.test' \
        "$long_password" "$long_password" \
        'smtp.example.test' '' 'smtp-user@example.test' \
        'smtp-password' 'no-reply@example.test' \
        | (
            cd "$INSTALL_ARGON2"
            JAVA_HOME= \
                PATH="$INSTALL_ARGON2/bin:/usr/bin:/bin" \
                BREW_PREFIX="$INSTALL_ACCEPTED/brew" \
                BREW_CALLS="$TEMP_DIR/brew-calls.log" \
                DOCKER_CALLS="$TEMP_DIR/argon2-docker-calls.log" \
                DOCKER_READY="$TEMP_DIR/docker-ready" \
                DOCKER_INSTALLED="$TEMP_DIR/docker-installed" \
                OPEN_CALLS="$TEMP_DIR/open-calls.log" \
                bash scripts/install.sh
        ) >"$TEMP_DIR/install-argon2.log" 2>&1; then
    :
else
    fail "Installer rejected an ARGON2 password longer than BCrypt's byte limit"
fi
grep -Fq 'algorithm: ARGON2' "$INSTALL_ARGON2/config/modules/security.yml" \
    || fail "Installer did not persist the selected ARGON2 password hash algorithm"
grep -Fq "password: '$long_password'" "$INSTALL_ARGON2/config/modules/security.yml" \
    || fail "Installer did not persist the selected ARGON2 Bootstrap Admin password"
if grep -Fq "$long_password" "$TEMP_DIR/install-argon2.log"; then
    fail "Installer echoed the ARGON2 Bootstrap Admin password"
fi

INSTALL_BCRYPT_TOO_LONG="$TEMP_DIR/install-bcrypt-too-long"
mkdir -p "$INSTALL_BCRYPT_TOO_LONG"
cp -R "$INSTALL_ACCEPTED/scripts" "$INSTALL_BCRYPT_TOO_LONG/"
cp -R "$INSTALL_ACCEPTED/bin" "$INSTALL_BCRYPT_TOO_LONG/"
if printf '%s\n' '' '' '' '' '' 'BCRYPT' 'admin@example.test' \
        "$long_password" "$long_password" \
        'smtp.example.test' '' 'smtp-user@example.test' \
        'smtp-password' 'no-reply@example.test' \
        | (
            cd "$INSTALL_BCRYPT_TOO_LONG"
            JAVA_HOME= \
                PATH="$INSTALL_BCRYPT_TOO_LONG/bin:/usr/bin:/bin" \
                BREW_PREFIX="$INSTALL_ACCEPTED/brew" \
                BREW_CALLS="$TEMP_DIR/brew-calls.log" \
                DOCKER_CALLS="$TEMP_DIR/bcrypt-docker-calls.log" \
                DOCKER_READY="$TEMP_DIR/docker-ready" \
                DOCKER_INSTALLED="$TEMP_DIR/docker-installed" \
                OPEN_CALLS="$TEMP_DIR/open-calls.log" \
                bash scripts/install.sh
        ) >"$TEMP_DIR/install-bcrypt-too-long.log" 2>&1; then
    fail "Installer accepted a BCrypt Bootstrap Admin password over 72 UTF-8 bytes"
fi
grep -Fq 'BCrypt passwords must not exceed 72 UTF-8 bytes' \
    "$TEMP_DIR/install-bcrypt-too-long.log" \
    || fail "Installer did not explain the BCrypt password byte limit"
[[ ! -e "$INSTALL_BCRYPT_TOO_LONG/config" && ! -e "$INSTALL_BCRYPT_TOO_LONG/.env" ]] \
    || fail "Invalid BCrypt password input left partial configuration"
if printf '%s\n' '' '' '' '' '' 'MD5' 'admin@example.test' \
        'admin-password-123' 'admin-password-123' \
        'smtp.example.test' '' 'smtp-user@example.test' \
        'smtp-password' 'no-reply@example.test' \
        | (
            cd "$INSTALL_BCRYPT_TOO_LONG"
            JAVA_HOME= \
                PATH="$INSTALL_BCRYPT_TOO_LONG/bin:/usr/bin:/bin" \
                BREW_PREFIX="$INSTALL_ACCEPTED/brew" \
                BREW_CALLS="$TEMP_DIR/brew-calls.log" \
                DOCKER_CALLS="$TEMP_DIR/md5-docker-calls.log" \
                DOCKER_READY="$TEMP_DIR/docker-ready" \
                DOCKER_INSTALLED="$TEMP_DIR/docker-installed" \
                OPEN_CALLS="$TEMP_DIR/open-calls.log" \
                bash scripts/install.sh
        ) >"$TEMP_DIR/install-md5.log" 2>&1; then
    fail "Installer accepted MD5 for creating new password hashes"
fi
grep -Fq 'MD5 is legacy verify-only' "$TEMP_DIR/install-md5.log" \
    || fail "Installer did not explain that MD5 is legacy verify-only"
[[ ! -e "$INSTALL_BCRYPT_TOO_LONG/config" && ! -e "$INSTALL_BCRYPT_TOO_LONG/.env" ]] \
    || fail "Rejected MD5 selection left partial configuration"

INSTALL_INVALID="$TEMP_DIR/install-invalid-config"
mkdir -p "$INSTALL_INVALID/scripts"
cp "$ROOT_DIR/scripts/install.sh" "$ROOT_DIR/scripts/os-prerequisites.sh" \
    "$ROOT_DIR/scripts/docker-compose.sh" "$ROOT_DIR/scripts/seed-password-policy-samples.sh" \
    "$INSTALL_INVALID/scripts/"
if printf '%s\n' '' '' '' '' '' '' 'admin@example.test' \
        'admin-password-123' 'admin-password-123' \
        'smtp.example.test' '' 'smtp-user@example.test' \
        'smtp-password' 'invalid-sender' \
        | (
            cd "$INSTALL_INVALID"
            JAVA_HOME= \
                PATH="$INSTALL_ACCEPTED/bin:/usr/bin:/bin" \
                BREW_PREFIX="$INSTALL_ACCEPTED/brew" \
                BREW_CALLS="$TEMP_DIR/brew-calls.log" \
                DOCKER_CALLS="$TEMP_DIR/accepted-docker-calls.log" \
                DOCKER_READY="$TEMP_DIR/docker-ready" \
                DOCKER_INSTALLED="$TEMP_DIR/docker-installed" \
                OPEN_CALLS="$TEMP_DIR/open-calls.log" \
                bash scripts/install.sh
        ) >"$TEMP_DIR/install-invalid.log" 2>&1; then
    fail "Installer accepted an invalid SMTP sender address"
fi
grep -Fq 'SMTP sender email is invalid.' "$TEMP_DIR/install-invalid.log" \
    || fail "Installer did not explain the invalid SMTP sender"
[[ ! -e "$INSTALL_INVALID/config" && ! -e "$INSTALL_INVALID/.env" ]] \
    || fail "Invalid input left partial configuration or credentials"
[[ -z "$(compgen -G "$INSTALL_INVALID/.javara-install.*")" ]] \
    || fail "Installer left temporary secret files after invalid input"

INSTALL_WRITE_FAILURE="$TEMP_DIR/install-write-failure"
mkdir -p "$INSTALL_WRITE_FAILURE/scripts" "$INSTALL_WRITE_FAILURE/bin"
cp "$ROOT_DIR/scripts/install.sh" "$ROOT_DIR/scripts/os-prerequisites.sh" \
    "$ROOT_DIR/scripts/docker-compose.sh" "$ROOT_DIR/scripts/seed-password-policy-samples.sh" \
    "$INSTALL_WRITE_FAILURE/scripts/"
cat > "$INSTALL_WRITE_FAILURE/bin/mkdir" <<'EOF'
#!/usr/bin/env bash
case " $* " in
    *"/config/modules"*)
        exit 1
        ;;
    *)
        exec /bin/mkdir "$@"
        ;;
esac
EOF
chmod +x "$INSTALL_WRITE_FAILURE/bin/mkdir"
if printf '%s\n' '' '' '' '' '' '' 'admin@example.test' \
        'admin-password-123' 'admin-password-123' \
        'smtp.example.test' '' 'smtp-user@example.test' \
        'smtp-password' 'no-reply@example.test' \
        | (
            cd "$INSTALL_WRITE_FAILURE"
            JAVA_HOME= \
                PATH="$INSTALL_WRITE_FAILURE/bin:$INSTALL_ACCEPTED/bin:/usr/bin:/bin" \
                BREW_PREFIX="$INSTALL_ACCEPTED/brew" \
                BREW_CALLS="$TEMP_DIR/brew-calls.log" \
                DOCKER_CALLS="$TEMP_DIR/accepted-docker-calls.log" \
                DOCKER_READY="$TEMP_DIR/docker-ready" \
                DOCKER_INSTALLED="$TEMP_DIR/docker-installed" \
                OPEN_CALLS="$TEMP_DIR/open-calls.log" \
                bash scripts/install.sh
        ) >"$TEMP_DIR/install-write-failure.log" 2>&1; then
    fail "Installer succeeded after configuration directory creation failed"
fi
[[ ! -e "$INSTALL_WRITE_FAILURE/config" && ! -e "$INSTALL_WRITE_FAILURE/.env" ]] \
    || fail "Configuration write failure left partial configuration or credentials"
[[ -z "$(compgen -G "$INSTALL_WRITE_FAILURE/.javara-install.*")" ]] \
    || fail "Configuration write failure left temporary secret files"

DOCKER_COMPOSE_NO_TTY="$TEMP_DIR/docker-compose-no-tty"
mkdir -p "$DOCKER_COMPOSE_NO_TTY/scripts" "$DOCKER_COMPOSE_NO_TTY/bin"
cp "$ROOT_DIR/scripts/docker-compose.sh" "$DOCKER_COMPOSE_NO_TTY/scripts/"
cat > "$DOCKER_COMPOSE_NO_TTY/bin/docker" <<'EOF'
#!/usr/bin/env bash
exit 1
EOF
cat > "$DOCKER_COMPOSE_NO_TTY/bin/sudo" <<'EOF'
#!/usr/bin/env bash
printf '%s\n' "$*" >> "$SUDO_CALLS"
exit 1
EOF
chmod +x "$DOCKER_COMPOSE_NO_TTY/bin/"*
if (
        cd "$DOCKER_COMPOSE_NO_TTY"
        PATH="$DOCKER_COMPOSE_NO_TTY/bin:/usr/bin:/bin" \
            SUDO_CALLS="$TEMP_DIR/docker-compose-sudo-calls.log" \
            bash scripts/docker-compose.sh ps </dev/null
    ) >"$TEMP_DIR/docker-compose-no-tty.log" 2>&1; then
    fail "Docker Compose wrapper succeeded without Docker access or sudo authentication"
fi
grep -Fq 'no interactive terminal is available' "$TEMP_DIR/docker-compose-no-tty.log" \
    || fail "Docker Compose wrapper did not explain its non-interactive sudo failure"
grep -Fxq -- '-n -v' "$TEMP_DIR/docker-compose-sudo-calls.log" \
    || fail "Docker Compose wrapper attempted interactive sudo without a TTY"

DOCKER_COMPOSE_SUDO="$TEMP_DIR/docker-compose-sudo"
mkdir -p "$DOCKER_COMPOSE_SUDO/scripts" "$DOCKER_COMPOSE_SUDO/bin"
cp "$ROOT_DIR/scripts/docker-compose.sh" "$DOCKER_COMPOSE_SUDO/scripts/"
cat > "$DOCKER_COMPOSE_SUDO/bin/docker" <<'EOF'
#!/usr/bin/env bash
exit 1
EOF
cat > "$DOCKER_COMPOSE_SUDO/bin/sudo" <<'EOF'
#!/usr/bin/env bash
printf '%s\n' "$*" >> "$SUDO_CALLS"
if [[ "$1" == "-n" && "$2" == "-v" ]]; then
    printf '%s\n' "authentication-output"
    exit 0
fi
if [[ "$1" == "env" ]]; then
    printf '%s\n' "compose-output"
    exit 0
fi
exit 1
EOF
chmod +x "$DOCKER_COMPOSE_SUDO/bin/"*
if (
        cd "$DOCKER_COMPOSE_SUDO"
        PATH="$DOCKER_COMPOSE_SUDO/bin:/usr/bin:/bin" \
            SUDO_CALLS="$TEMP_DIR/docker-compose-sudo-success-calls.log" \
            SUDO_ASKPASS="$TEMP_DIR/unneeded-askpass" \
            COMPOSE_FILE="compose.custom.yml" \
            COMPOSE_PROJECT_NAME="javara-review-test" \
            DOCKER_CONTEXT="remote-test-context" \
            UNLISTED_SECRET="must-not-pass-through" \
            bash scripts/docker-compose.sh ps
    ) >"$TEMP_DIR/docker-compose-sudo-success.log" 2>&1; then
    :
else
    fail "Docker Compose wrapper failed to run through authenticated sudo"
fi
grep -Fq 'compose-output' "$TEMP_DIR/docker-compose-sudo-success.log" \
    || fail "Docker Compose wrapper did not preserve the compose command output"
if grep -Fq 'authentication-output' "$TEMP_DIR/docker-compose-sudo-success.log"; then
    fail "Sudo authentication output polluted Docker Compose output"
fi
grep -Fq -- '-n -v' "$TEMP_DIR/docker-compose-sudo-success-calls.log" \
    || fail "Docker Compose wrapper did not prefer cached non-interactive sudo"
if grep -Fq -- '-A -v' "$TEMP_DIR/docker-compose-sudo-success-calls.log"; then
    fail "Docker Compose wrapper opened askpass despite cached sudo credentials"
fi
grep -Fq 'COMPOSE_FILE=compose.custom.yml' "$TEMP_DIR/docker-compose-sudo-success-calls.log" \
    || fail "Docker Compose wrapper did not preserve COMPOSE_FILE"
grep -Fq 'COMPOSE_PROJECT_NAME=javara-review-test' "$TEMP_DIR/docker-compose-sudo-success-calls.log" \
    || fail "Docker Compose wrapper did not preserve COMPOSE_PROJECT_NAME"
grep -Fq 'DOCKER_CONTEXT=remote-test-context' "$TEMP_DIR/docker-compose-sudo-success-calls.log" \
    || fail "Docker Compose wrapper did not preserve DOCKER_CONTEXT"
if grep -Fq 'must-not-pass-through' "$TEMP_DIR/docker-compose-sudo-success-calls.log"; then
    fail "Docker Compose wrapper passed an unrelated environment secret to sudo"
fi

INSTALL_PARTIAL="$TEMP_DIR/install-partial-config"
mkdir -p "$INSTALL_PARTIAL/scripts" "$INSTALL_PARTIAL/config"
cp "$ROOT_DIR/scripts/install.sh" "$ROOT_DIR/scripts/os-prerequisites.sh" \
    "$ROOT_DIR/scripts/docker-compose.sh" "$ROOT_DIR/scripts/seed-password-policy-samples.sh" \
    "$INSTALL_PARTIAL/scripts/"
printf '%s\n' 'user configuration sentinel' > "$INSTALL_PARTIAL/config/application.yml"
cat > "$INSTALL_PARTIAL/.env" <<'EOF'
POSTGRES_USER=javara
POSTGRES_PASSWORD=abc123
POSTGRES_DB=javara
POSTGRES_PORT=5432
REDIS_PASSWORD=def456
REDIS_PORT=6379
EOF
cp "$INSTALL_PARTIAL/config/application.yml" "$TEMP_DIR/partial-config-before.yml"
if (
        cd "$INSTALL_PARTIAL"
        JAVA_HOME= \
            PATH="$INSTALL_ACCEPTED/bin:/usr/bin:/bin" \
            BREW_PREFIX="$INSTALL_ACCEPTED/brew" \
            BREW_CALLS="$TEMP_DIR/brew-calls.log" \
            DOCKER_CALLS="$TEMP_DIR/accepted-docker-calls.log" \
            DOCKER_READY="$TEMP_DIR/docker-ready" \
            DOCKER_INSTALLED="$TEMP_DIR/docker-installed" \
            OPEN_CALLS="$TEMP_DIR/open-calls.log" \
            bash scripts/install.sh
    ) >"$TEMP_DIR/install-partial.log" 2>&1; then
    fail "Installer overwrote or accepted a partial existing configuration"
fi
grep -Fq 'existing or partial ./config directory' "$TEMP_DIR/install-partial.log" \
    || fail "Installer did not explain how it handles partial existing configuration"
assert_file_equals "$TEMP_DIR/partial-config-before.yml" \
    "$INSTALL_PARTIAL/config/application.yml"
[[ ! -e "$INSTALL_PARTIAL/config/modules" ]] \
    || fail "Installer modified a partial existing configuration"

cp "$TEMP_DIR/brew-calls.log" "$TEMP_DIR/brew-calls-before-rerun.log"
cp "$INSTALL_ACCEPTED/.env" "$TEMP_DIR/env-before-rerun"
cp "$INSTALL_ACCEPTED/config/modules/smtp.yml" "$TEMP_DIR/smtp-before-rerun.yml"
if (
        cd "$INSTALL_ACCEPTED"
        JAVA_HOME= \
            PATH="$INSTALL_ACCEPTED/bin:/usr/bin:/bin" \
            BREW_PREFIX="$INSTALL_ACCEPTED/brew" \
            BREW_CALLS="$TEMP_DIR/brew-calls.log" \
            DOCKER_CALLS="$TEMP_DIR/accepted-docker-calls.log" \
            DOCKER_READY="$TEMP_DIR/docker-ready" \
            DOCKER_INSTALLED="$TEMP_DIR/docker-installed" \
            OPEN_CALLS="$TEMP_DIR/open-calls.log" \
            bash scripts/install.sh
    ) >"$TEMP_DIR/install-rerun.log" 2>&1; then
    :
else
    fail "Installer failed when rerun with existing local configuration"
fi
grep -Fq 'Reusing the existing local configuration' "$TEMP_DIR/install-rerun.log" \
    || fail "Installer did not reuse existing configuration on rerun"
assert_file_equals "$TEMP_DIR/brew-calls-before-rerun.log" "$TEMP_DIR/brew-calls.log"
assert_file_equals "$TEMP_DIR/env-before-rerun" "$INSTALL_ACCEPTED/.env"
assert_file_equals "$TEMP_DIR/smtp-before-rerun.yml" \
    "$INSTALL_ACCEPTED/config/modules/smtp.yml"

printf '%s\n' "Setup and install script regression tests passed."
