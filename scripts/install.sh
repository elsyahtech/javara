#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

confirm() {
    local prompt=$1
    local answer
    printf '%s' "$prompt [y/N] " >&2
    read -r answer
    [[ "$answer" == "y" || "$answer" == "Y" ]]
}

ensure_sudo_access() {
    if sudo -n -v >/dev/null 2>&1; then
        return 0
    fi
    if [[ -n "${SUDO_ASKPASS:-}" ]] && sudo -A -v >/dev/null; then
        return 0
    fi
    if [[ -t 0 && -t 2 ]]; then
        if sudo -v >/dev/null; then
            return 0
        fi
        printf '%s\n' "Could not obtain administrator privileges through sudo." >&2
        return 1
    fi
    printf '%s\n' "Administrator access requires sudo authentication, but no interactive terminal is available." >&2
    printf '%s\n' "Run this command from a terminal, configure sudo access, or grant Docker socket access if only Docker access is needed." >&2
    return 1
}

run_as_admin() {
    if (( EUID == 0 )); then
        "$@"
    elif command -v sudo >/dev/null 2>&1; then
        ensure_sudo_access || return 1
        sudo "$@"
    else
        printf '%s\n' "Administrator privileges are required; run as root or install sudo." >&2
        return 1
    fi
}

for required_script in os-prerequisites.sh docker-compose.sh seed-password-policy-samples.sh; do
    if [[ ! -f "$ROOT_DIR/scripts/$required_script" || ! -r "$ROOT_DIR/scripts/$required_script" ]]; then
        printf 'Required installer helper is missing or unreadable: scripts/%s\n' \
            "$required_script" >&2
        exit 1
    fi
done

source "$ROOT_DIR/scripts/os-prerequisites.sh"

docker_command_with_timeout() {
    if command -v timeout >/dev/null 2>&1; then
        timeout 10 "$@"
    elif command -v gtimeout >/dev/null 2>&1; then
        gtimeout 10 "$@"
    elif command -v perl >/dev/null 2>&1; then
        perl -e 'alarm shift; exec @ARGV or die "exec: $!"' 10 "$@"
    else
        "$@"
    fi
}

java_major() {
    local java_command=$1
    "$java_command" -version 2>&1 \
        | sed -nE 's/.*version "([0-9]+).*/\1/p' \
        | head -n 1
}

is_jdk_25_or_newer() {
    local java_command=$1
    local major
    [[ -x "$java_command" && -x "${java_command%/java}/javac" ]] || return 1
    major="$(java_major "$java_command")"
    [[ "$major" =~ ^[0-9]+$ ]] && (( major >= 25 ))
}

has_java_25() {
    if [[ -n "${JAVA_HOME:-}" ]] && is_jdk_25_or_newer "$JAVA_HOME/bin/java"; then
        return 0
    fi
    if command -v java >/dev/null 2>&1 \
            && is_jdk_25_or_newer "$(command -v java)"; then
        return 0
    fi
    if [[ "$(uname -s)" == "Darwin" ]] && command -v brew >/dev/null 2>&1; then
        local brew_prefix
        brew_prefix="$(brew --prefix openjdk@25 2>/dev/null || true)"
        if [[ -n "$brew_prefix" ]] \
                && is_jdk_25_or_newer "$brew_prefix/libexec/openjdk.jdk/Contents/Home/bin/java"; then
            return 0
        fi
    fi
    return 1
}

has_docker_compose() {
    command -v docker >/dev/null 2>&1 \
            && docker compose version >/dev/null 2>&1
}

ensure_docker_compose() {
    if has_docker_compose; then
        return 0
    fi
    if [[ "$(uname -s)" == "Darwin" ]] \
            && command -v open >/dev/null 2>&1; then
        if ! open -a Docker; then
            printf '%s\n' "Could not open Docker Desktop to initialize its command-line tools." >&2
            return 1
        fi
        for ((attempt = 0; attempt < 60; attempt++)); do
            if has_docker_compose; then
                return 0
            fi
            sleep 2
        done
    fi
    printf '%s\n' "Docker Engine with Docker Compose v2 was not found after the installation attempt." >&2
    return 1
}

docker_daemon_ready() {
    if docker_command_with_timeout docker info >/dev/null 2>&1; then
        return 0
    fi
    if [[ "$(uname -s)" == "Linux" ]] \
            && command -v sudo >/dev/null 2>&1 \
            && docker_command_with_timeout sudo -n docker info >/dev/null 2>&1; then
        return 0
    fi
    return 1
}

start_docker_service() {
    if docker_daemon_ready; then
        return 0
    fi

    case "$(uname -s)" in
        Darwin)
            if ! command -v open >/dev/null 2>&1; then
                printf '%s\n' "Docker Desktop is not running and the macOS 'open' command is unavailable." >&2
                return 1
            fi
            if ! open -a Docker; then
                printf '%s\n' "Could not start Docker Desktop. Open it manually, then rerun 'make install'." >&2
                return 1
            fi
            ;;
        Linux)
            if ! command -v systemctl >/dev/null 2>&1 \
                    || ! systemctl show-environment >/dev/null 2>&1; then
                printf '%s\n' "Docker is not running and systemd is unavailable. Start Docker manually, then rerun 'make install'." >&2
                return 1
            fi
            if ! run_as_admin systemctl start docker; then
                printf '%s\n' "Could not start the Docker service. Start it manually, then rerun 'make install'." >&2
                return 1
            fi
            ;;
        *)
            printf '%s\n' "Start Docker manually on this operating system, then rerun 'make install'." >&2
            return 1
            ;;
    esac

    printf '%s\n' "Waiting for Docker Engine to become ready."
    if [[ "$(uname -s)" == "Linux" ]] \
            && command -v sudo >/dev/null 2>&1 \
            && docker_command_with_timeout sudo -n docker info >/dev/null 2>&1; then
        return 0
    fi
    local deadline=$((SECONDS + 120))
    while (( SECONDS < deadline )); do
        if docker_command_with_timeout docker info >/dev/null 2>&1; then
            return 0
        fi
        sleep 2
    done
    if [[ "$(uname -s)" == "Linux" ]] \
            && command -v sudo >/dev/null 2>&1; then
        docker_command_with_timeout sudo -n docker info >/dev/null 2>&1 && return 0
    fi

    printf '%s\n' "Docker Engine did not become ready. Start it manually, then rerun 'make install'." >&2
    return 1
}

yaml_quote() {
    printf "'%s'" "$(printf '%s' "$1" | sed "s/'/''/g")"
}

random_secret() {
    local secret
    secret="$(od -An -N32 -tx1 /dev/urandom | tr -d ' \n')" || {
        printf '%s\n' "Could not generate local service credentials." >&2
        return 1
    }
    if [[ ! "$secret" =~ ^[0-9a-f]{64}$ ]]; then
        printf '%s\n' "Could not generate valid local service credentials." >&2
        return 1
    fi
    printf '%s\n' "$secret"
}

write_local_environment() {
    local stage_dir=$1
    local postgres_password redis_password
    postgres_password="$(random_secret)" || return 1
    redis_password="$(random_secret)" || return 1
    cat > "$stage_dir/.env" <<EOF || return 1
POSTGRES_USER=javara
POSTGRES_PASSWORD=$postgres_password
POSTGRES_DB=javara
POSTGRES_PORT=5432
REDIS_PASSWORD=$redis_password
REDIS_PORT=6379
EOF
    chmod 600 "$stage_dir/.env" || return 1
}

read_env_value() {
    local env_file=$1
    local name=$2
    local value
    value="$(awk -F= -v key="$name" '
        $1 == key {
            count++
            value = substr($0, index($0, "=") + 1)
        }
        END {
            if (count != 1) {
                exit 1
            }
            print value
        }
    ' "$env_file")" || {
        printf 'The local .env file must contain exactly one %s value.\n' "$name" >&2
        return 1
    }
    if [[ -z "$value" || ! "$value" =~ ^[A-Za-z0-9._-]+$ ]]; then
        printf 'The local .env value %s is empty or contains unsupported characters.\n' "$name" >&2
        return 1
    fi
    printf '%s\n' "$value"
}

validate_port() {
    local label=$1
    local value=$2
    if [[ ! "$value" =~ ^[0-9]{1,5}$ ]] \
            || (( 10#$value < 1 || 10#$value > 65535 )); then
        printf '%s must be a TCP port from 1 to 65535.\n' "$label" >&2
        return 1
    fi
}

load_local_environment() {
    local env_file=$1
    POSTGRES_USER="$(read_env_value "$env_file" POSTGRES_USER)" || return 1
    POSTGRES_PASSWORD="$(read_env_value "$env_file" POSTGRES_PASSWORD)" || return 1
    POSTGRES_DB="$(read_env_value "$env_file" POSTGRES_DB)" || return 1
    POSTGRES_PORT="$(read_env_value "$env_file" POSTGRES_PORT)" || return 1
    REDIS_PASSWORD="$(read_env_value "$env_file" REDIS_PASSWORD)" || return 1
    REDIS_PORT="$(read_env_value "$env_file" REDIS_PORT)" || return 1
    validate_port POSTGRES_PORT "$POSTGRES_PORT" || return 1
    validate_port REDIS_PORT "$REDIS_PORT" || return 1
}

required_config_files() {
    printf '%s\n' \
        config/application.yml \
        config/modules/database.yml \
        config/modules/redis.yml \
        config/modules/security.yml \
        config/modules/server.yml \
        config/modules/smtp.yml \
        config/modules/tenancy.yml
}

config_is_complete() {
    local file
    while IFS= read -r file; do
        [[ -f "$ROOT_DIR/$file" ]] || return 1
    done < <(required_config_files)
}

prompt_default() {
    local prompt=$1
    local default_value=$2
    local variable_name=$3
    local value
    printf '%s' "$prompt [$default_value]: " >&2
    if ! read -r value; then
        printf '%s\n' "Input ended before installation configuration was complete." >&2
        return 1
    fi
    printf -v "$variable_name" '%s' "${value:-$default_value}"
}

prompt_secret() {
    local prompt=$1
    local variable_name=$2
    local value
    printf '%s' "$prompt: " >&2
    if ! read -r -s value; then
        printf '\n%s\n' "Input ended before installation configuration was complete." >&2
        return 1
    fi
    printf '\n' >&2
    printf -v "$variable_name" '%s' "$value"
}

validate_install_configuration() {
    TENANCY_MODE="$(printf '%s' "$TENANCY_MODE" | tr '[:lower:]' '[:upper:]')"
    PASSWORD_HASH_ALGORITHM="$(printf '%s' "$PASSWORD_HASH_ALGORITHM" | tr '[:lower:]' '[:upper:]')"
    if [[ -z "${APP_NAME//[[:space:]]/}" ]] \
            || (( ${#APP_NAME} > 80 )) \
            || [[ "$APP_NAME" =~ [[:cntrl:]] ]]; then
        printf '%s\n' "Application name must contain 1 to 80 printable characters." >&2
        return 1
    fi
    if [[ "$SERVER_ADDRESS" == \[*\] ]]; then
        SERVER_ADDRESS="${SERVER_ADDRESS:1:${#SERVER_ADDRESS}-2}"
    elif [[ "$SERVER_ADDRESS" == *'['* || "$SERVER_ADDRESS" == *']'* ]]; then
        printf '%s\n' "Server address must not contain unmatched brackets." >&2
        return 1
    fi
    if [[ -z "$SERVER_ADDRESS" || "$SERVER_ADDRESS" =~ [^A-Za-z0-9._:%-] ]]; then
        printf '%s\n' "Server address must be a hostname (use Punycode for international domains), IPv4, or IPv6 address." >&2
        return 1
    fi
    validate_port SERVER_PORT "$SERVER_PORT" || return 1
    if [[ ! "$APP_TIME_ZONE" =~ ^[A-Za-z0-9_+-]+(/[A-Za-z0-9_+-]+)*$ ]] \
            || { [[ "$APP_TIME_ZONE" != "UTC" ]] \
                && [[ ! -f "/usr/share/zoneinfo/$APP_TIME_ZONE" ]] \
                && [[ ! -f "/var/db/timezone/zoneinfo/$APP_TIME_ZONE" ]]; }; then
        printf '%s\n' "Enter a valid IANA timezone available on this system (for example UTC or Asia/Jakarta)." >&2
        return 1
    fi
    case "$TENANCY_MODE" in
        SINGLE|SHARED) ;;
        *)
            printf '%s\n' "Tenancy mode must be SINGLE or SHARED." >&2
            return 1
            ;;
    esac
    case "$PASSWORD_HASH_ALGORITHM" in
        BCRYPT|ARGON2) ;;
        *)
            printf '%s\n' "Password hash algorithm must be BCRYPT or ARGON2; MD5 is legacy verify-only." >&2
            return 1
            ;;
    esac
    if [[ ! "$ADMIN_EMAIL" =~ ^[^[:space:]@]+@[^[:space:]@]+\.[^[:space:]@]+$ ]]; then
        printf '%s\n' "Bootstrap Admin email is invalid." >&2
        return 1
    fi
    local password_length password_bytes
    password_length=${#ADMIN_PASSWORD}
    password_bytes="$(LC_ALL=C printf '%s' "$ADMIN_PASSWORD" | wc -c | tr -d '[:space:]')"
    if (( password_length < 12 )) \
            || [[ "$ADMIN_PASSWORD" != "$ADMIN_PASSWORD_CONFIRMATION" ]]; then
        printf '%s\n' "Bootstrap Admin passwords must match and contain at least 12 characters." >&2
        return 1
    fi
    if [[ "$PASSWORD_HASH_ALGORITHM" == "BCRYPT" ]] && (( password_bytes > 72 )); then
        printf '%s\n' "BCrypt passwords must not exceed 72 UTF-8 bytes; choose ARGON2 for longer passwords." >&2
        return 1
    fi
    if [[ ! "$SMTP_HOST" =~ ^[A-Za-z0-9.-]+$ ]]; then
        printf '%s\n' "SMTP host is invalid." >&2
        return 1
    fi
    validate_port SMTP_PORT "$SMTP_PORT" || return 1
    if [[ -z "${SMTP_USERNAME//[[:space:]]/}" || -z "$SMTP_PASSWORD" ]]; then
        printf '%s\n' "SMTP username and password are required." >&2
        return 1
    fi
    if [[ ! "$SMTP_SENDER" =~ ^[^[:space:]@]+@[^[:space:]@]+\.[^[:space:]@]+$ ]]; then
        printf '%s\n' "SMTP sender email is invalid." >&2
        return 1
    fi
}

collect_install_configuration() {
    prompt_default "Application name" "JAVARA" APP_NAME || return 1
    prompt_default "Server address" "127.0.0.1" SERVER_ADDRESS || return 1
    prompt_default "Server port" "8080" SERVER_PORT || return 1
    prompt_default "Application timezone" "UTC" APP_TIME_ZONE || return 1
    prompt_default "Tenancy mode (SINGLE/SHARED)" "SINGLE" TENANCY_MODE || return 1
    prompt_default "Password hash algorithm (BCRYPT/ARGON2)" "BCRYPT" PASSWORD_HASH_ALGORITHM || return 1
    prompt_default "Bootstrap Admin email" "" ADMIN_EMAIL || return 1
    prompt_secret "Bootstrap Admin password (minimum 12 characters)" ADMIN_PASSWORD || return 1
    prompt_secret "Confirm Bootstrap Admin password" ADMIN_PASSWORD_CONFIRMATION || return 1
    prompt_default "SMTP host" "" SMTP_HOST || return 1
    prompt_default "SMTP port" "587" SMTP_PORT || return 1
    prompt_default "SMTP username" "" SMTP_USERNAME || return 1
    prompt_secret "SMTP password" SMTP_PASSWORD || return 1
    prompt_default "SMTP sender email" "" SMTP_SENDER || return 1
    validate_install_configuration
}

write_configuration_stage() {
    local stage_dir=$1
    local config_dir="$stage_dir/config"
    local rate_limit_hmac_secret
    rate_limit_hmac_secret="$(random_secret)" || return 1
    mkdir -m 700 "$config_dir" || return 1
    mkdir -m 700 "$config_dir/modules" || return 1

    cat > "$config_dir/application.yml" <<EOF || return 1
app:
  name: $(yaml_quote "$APP_NAME")
  time-zone: $(yaml_quote "$APP_TIME_ZONE")
EOF
    cat > "$config_dir/modules/server.yml" <<EOF || return 1
server:
  address: $(yaml_quote "$SERVER_ADDRESS")
  port: $SERVER_PORT
EOF
    cat > "$config_dir/modules/database.yml" <<EOF || return 1
spring:
  datasource:
    url: jdbc:postgresql://127.0.0.1:$POSTGRES_PORT/$POSTGRES_DB
    username: $(yaml_quote "$POSTGRES_USER")
    password: $(yaml_quote "$POSTGRES_PASSWORD")
EOF
    cat > "$config_dir/modules/redis.yml" <<EOF || return 1
spring:
  data:
    redis:
      host: 127.0.0.1
      port: $REDIS_PORT
      password: $(yaml_quote "$REDIS_PASSWORD")
EOF
    cat > "$config_dir/modules/security.yml" <<EOF || return 1
app:
  features:
    rate-limiting: true
  security:
    rate-limits:
      key-hmac-secret: $(yaml_quote "$rate_limit_hmac_secret")
      max-identity-body-bytes: 65536
        rate-limits:
          endpoints:
            - id: account-login
              method: POST
              path: /api/v1/account/login
              max-requests: 10
              window: 1m
              keys:
                - IP
                - IDENTITY
              identity-source: body.email
              identity-normalization:
                - TRIM
                - LOWERCASE
    password:
      algorithm: $PASSWORD_HASH_ALGORITHM
    bootstrap-admin:
      enabled: true
      email: $(yaml_quote "$ADMIN_EMAIL")
      password: $(yaml_quote "$ADMIN_PASSWORD")
EOF
    cat > "$config_dir/modules/smtp.yml" <<EOF || return 1
app:
  email:
    smtp:
      host: $(yaml_quote "$SMTP_HOST")
      port: $SMTP_PORT
      username: $(yaml_quote "$SMTP_USERNAME")
      password: $(yaml_quote "$SMTP_PASSWORD")
      sender: $(yaml_quote "$SMTP_SENDER")
      starttls-enabled: true
EOF
    cat > "$config_dir/modules/tenancy.yml" <<EOF || return 1
app:
  tenancy:
    mode: $TENANCY_MODE
EOF
    chmod 600 "$config_dir/application.yml" || return 1
    find "$config_dir/modules" -type f -name '*.yml' -exec chmod 600 {} + || return 1
    bash scripts/seed-password-policy-samples.sh "$config_dir/security" || return 1
    chmod 700 "$config_dir/security" || return 1
}

install_stage_dir=""
cleanup_install_stage() {
    case "$install_stage_dir" in
        "$ROOT_DIR"/.javara-install.*)
            [[ -d "$install_stage_dir" ]] && rm -rf -- "$install_stage_dir"
            ;;
    esac
}

start_local_services() {
    ensure_docker_compose || return 1
    start_docker_service || return 1
    if ! bash scripts/docker-compose.sh up -d --wait --wait-timeout 120; then
        printf '%s\n' "PostgreSQL and Redis did not become healthy. Existing Docker volumes were left untouched." >&2
        return 1
    fi
}

missing_prerequisites=()
if ! has_java_25; then
    missing_prerequisites+=("JDK 25 or newer")
fi
if ! has_docker_compose; then
    missing_prerequisites+=("Docker Engine with Docker Compose v2")
fi

if (( ${#missing_prerequisites[@]} == 0 )); then
    printf '%s\n' "JDK 25+ and Docker Compose v2 are available."
else
    printf '%s\n' "Missing prerequisites:"
    printf '  - %s\n' "${missing_prerequisites[@]}"
    printf '%s\n' "The installer can offer to install them using the supported OS package manager."
    if ! confirm "Install the missing prerequisites now?"; then
        printf '%s\n' "No changes made. Install the prerequisites manually, then rerun 'make install'."
        exit 1
    fi
    if ! install_prerequisites; then
        printf '%s\n' "Prerequisite installation failed. No application configuration or local services were changed." >&2
        exit 1
    fi
    if ! has_java_25; then
        printf '%s\n' "JDK 25 or newer was not found after the installation attempt." >&2
        exit 1
    fi
fi
if ! has_docker_compose; then
    ensure_docker_compose || exit 1
fi

install_stage_dir="$(mktemp -d "$ROOT_DIR/.javara-install.XXXXXX")"
trap cleanup_install_stage EXIT
config_is_ready=false
if [[ -e "$ROOT_DIR/config" ]]; then
    if [[ ! -f "$ROOT_DIR/.env" ]] || ! config_is_complete; then
        printf '%s\n' "An existing or partial ./config directory was found. It was left untouched; review it before rerunning 'make install'." >&2
        exit 1
    fi
    config_is_ready=true
fi

environment_file="$ROOT_DIR/.env"
if [[ ! -f "$environment_file" ]]; then
    write_local_environment "$install_stage_dir" || exit 1
    environment_file="$install_stage_dir/.env"
fi
load_local_environment "$environment_file" || exit 1

if [[ "$config_is_ready" != true ]]; then
    collect_install_configuration || exit 1
    write_configuration_stage "$install_stage_dir" || exit 1
    environment_created=false
    if [[ ! -f "$ROOT_DIR/.env" ]]; then
        if ! mv "$install_stage_dir/.env" "$ROOT_DIR/.env"; then
            printf '%s\n' "Could not save local environment credentials." >&2
            exit 1
        fi
        environment_file="$ROOT_DIR/.env"
        environment_created=true
    fi
    if ! mv "$install_stage_dir/config" "$ROOT_DIR/config"; then
        if [[ "$environment_created" == true ]]; then
            rm -f -- "$ROOT_DIR/.env"
        fi
        printf '%s\n' "Could not save generated application configuration." >&2
        exit 1
    fi
    printf '%s\n' "Created protected local configuration in .env and ./config/."
else
    printf '%s\n' "Reusing the existing local configuration; no config files were overwritten."
fi

start_local_services || exit 1

printf '\n%s\n' "PostgreSQL 16 and Redis 7 are healthy in Docker."
printf '%s\n' "Configuration is ready. Run 'make run' to start JAVARA."
