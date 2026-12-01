#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

. "$ROOT_DIR/scripts/configuration-support.sh"

APPLICATION_CONFIG="config/application.yml"
JWT_CONFIG="config/jwt.yml"
PRIVATE_KEY="config/security/jwt-private.pem"
PUBLIC_KEY="config/security/jwt-public.pem"
KEY_ID_FILE="config/security/jwt-key-id"

if [[ ! -f "$APPLICATION_CONFIG" ]]; then
    printf '%s\n' "Run 'make setup' or 'make install' before 'make jwt-setup'." >&2
    exit 1
fi

ensure_runtime_config_target "$JWT_CONFIG"
mkdir -p config/security

if { [[ -f "$PRIVATE_KEY" ]] && [[ ! -f "$PUBLIC_KEY" ]]; } \
        || { [[ ! -f "$PRIVATE_KEY" ]] && [[ -f "$PUBLIC_KEY" ]]; }; then
    printf '%s\n' "Only one JWT key file exists. Restore the matching key pair before continuing." >&2
    exit 1
fi

if [[ ! -f "$PRIVATE_KEY" ]]; then
    command -v openssl >/dev/null 2>&1 || {
        printf '%s\n' "OpenSSL is required to generate the JAVARA RSA signing key." >&2
        exit 1
    }

    private_temp="$(mktemp config/security/jwt-private.XXXXXX)"
    public_temp="$(mktemp config/security/jwt-public.XXXXXX)"
    if ! openssl genpkey -algorithm RSA \
            -pkeyopt rsa_keygen_bits:3072 \
            -out "$private_temp" \
            >/dev/null 2>&1 \
            || ! openssl pkey -in "$private_temp" -pubout -out "$public_temp" \
                >/dev/null 2>&1; then
        rm -f "$private_temp" "$public_temp"
        printf '%s\n' "Could not generate the JAVARA RSA signing key pair." >&2
        exit 1
    fi
    chmod 600 "$private_temp"
    chmod 644 "$public_temp"
    mv "$private_temp" "$PRIVATE_KEY"
    mv "$public_temp" "$PUBLIC_KEY"
fi

if [[ ! -f "$KEY_ID_FILE" ]]; then
    command -v openssl >/dev/null 2>&1 || {
        printf '%s\n' "OpenSSL is required to create the JAVARA key identifier." >&2
        exit 1
    }
    openssl rand -hex 16 > "$KEY_ID_FILE"
    chmod 600 "$KEY_ID_FILE"
fi

key_id="$(tr -d '[:space:]' < "$KEY_ID_FILE")"
[[ "$key_id" =~ ^[A-Za-z0-9._-]{1,64}$ ]] || {
    printf '%s\n' "The configured JWT key identifier is invalid." >&2
    exit 1
}

issuer="$(read_setup_value 'Public JAVARA issuer URL' 'http://localhost:8080')"
if [[ "$issuer" =~ [[:space:]\?#@] ]] \
        || ! [[ "$issuer" =~ ^https://[A-Za-z0-9.-]+(:[0-9]{1,5})?(/[^[:space:]\?#@]*)?$ \
                || "$issuer" =~ ^http://(localhost|127\.0\.0\.1)(:[0-9]{1,5})?(/[^[:space:]\?#@]*)?$ ]]; then
    printf '%s\n' "Issuer must be an HTTPS URL (HTTP is allowed only for localhost development)." >&2
    exit 1
fi

audience="$(read_setup_value 'Default API audience' 'javara-api')"
[[ "$audience" =~ ^[A-Za-z0-9][A-Za-z0-9._:-]{0,199}$ ]] || {
    printf '%s\n' "Audience must be a non-empty identifier using letters, numbers, dot, underscore, colon, or hyphen." >&2
    exit 1
}

parse_claim_mappings() {
    local token_type=$1 mappings=$2 entry claim source previous
    local -a entries seen
    local output=
    [[ -z "$mappings" ]] && return 0
    IFS=',' read -r -a entries <<< "$mappings"
    for entry in "${entries[@]}"; do
        [[ "$entry" == *=* && "${entry#*=}" != *"="* ]] || {
            printf '%s\n' "Claim mappings must use comma-separated claim=source pairs." >&2
            return 1
        }
        claim="${entry%%=*}"
        source="${entry#*=}"
        [[ "$claim" =~ ^[A-Za-z][A-Za-z0-9._-]{0,127}$ ]] || {
            printf '%s\n' "Custom claim names must use letters, numbers, dot, underscore, or hyphen." >&2
            return 1
        }
        case "$claim" in
            iss|sub|aud|exp|iat|nbf|jti|sid|scope|email|tenant_id|auth_time|amr|principal_type|client_id|roles)
                printf 'Claim name is reserved: %s\n' "$claim" >&2
                return 1
                ;;
        esac
        case "$token_type:$source" in
            user:sub|user:email|user:tenant_id|user:scope|user:auth_time|user:amr|user:sid|user:jti|\
            service:sub|service:client_id|service:scope|service:principal_type)
                ;;
            *)
                printf 'Unsupported %s token claim source: %s\n' "$token_type" "$source" >&2
                return 1
                ;;
        esac
        for previous in "${seen[@]}"; do
            [[ "$previous" != "$claim" ]] || {
                printf 'Duplicate custom claim name: %s\n' "$claim" >&2
                return 1
            }
        done
        seen+=("$claim")
        output+="        $claim: $source"$'\n'
    done
    printf '%s' "$output"
}

user_claim_mappings="$(read_setup_value \
    'User token claim aliases (claim=source, comma-separated; blank for none)' '')"
user_claim_yaml="$(parse_claim_mappings user "$user_claim_mappings")" || exit 1
service_claim_mappings="$(read_setup_value \
    'Service token claim aliases (claim=source, comma-separated; blank for none)' '')"
service_claim_yaml="$(parse_claim_mappings service "$service_claim_mappings")" || exit 1

if [[ -f "$JWT_CONFIG" ]]; then
    read -r -p "Replace existing $JWT_CONFIG? [y/N] " overwrite
    if [[ "$overwrite" != "y" && "$overwrite" != "Y" ]]; then
        printf '%s\n' "JWT configuration was not changed."
        exit 0
    fi
fi

internal_hmac_key=
if [[ -f "$JWT_CONFIG" ]]; then
    internal_hmac_key="$(sed -n \
        "s/^[[:space:]]*internal-hmac-key:[[:space:]]*'\([^']*\)'.*/\1/p" \
        "$JWT_CONFIG" | tail -n 1)"
fi
if [[ -z "$internal_hmac_key" ]]; then
    internal_hmac_key="$(sed -n \
        "s/^[[:space:]]*internal-hmac-key:[[:space:]]*'\([^']*\)'.*/\1/p" \
        "$APPLICATION_CONFIG" | tail -n 1)"
fi
if [[ -z "$internal_hmac_key" ]]; then
    command -v openssl >/dev/null 2>&1 || {
        printf '%s\n' "OpenSSL is required to generate the internal HMAC key." >&2
        exit 1
    }
    internal_hmac_key="$(openssl rand -base64 32 | tr -d '\n')"
fi

ensure_runtime_config_imports "$APPLICATION_CONFIG" optional:file:./config/jwt.yml
temp_file="$(mktemp config/jwt.yml.XXXXXX)"
cat > "$temp_file" <<EOF
app:
  security:
    jwt:
      signing-key: ''
      internal-hmac-key: $(yaml_quote "$internal_hmac_key")
      issuer: $(yaml_quote "$issuer")
      audience: $(yaml_quote "$audience")
      active-key-id: $(yaml_quote "$key_id")
      private-key-location: file:./config/security/jwt-private.pem
      public-key-location: file:./config/security/jwt-public.pem
$(if [[ -n "$user_claim_yaml" ]]; then
    printf '%s\n' '      user-claim-mappings:'
    printf '%s' "$user_claim_yaml"
fi)
$(if [[ -n "$service_claim_yaml" ]]; then
    printf '%s\n' '      service-claim-mappings:'
    printf '%s' "$service_claim_yaml"
fi)
EOF
commit_runtime_config "$temp_file" "$JWT_CONFIG"

printf '\n%s\n' "JAVARA JWT issuer configuration saved to $JWT_CONFIG."
printf '%s\n' "The private key remains in config/security and is excluded from Git."
printf '%s\n' "Do not replace an active key without first publishing the previous public key for the token overlap period."
