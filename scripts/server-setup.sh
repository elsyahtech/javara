#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

# shellcheck source=scripts/configuration-support.sh
. "$ROOT_DIR/scripts/configuration-support.sh"

SERVER_CONFIG="config/server.yml"
APPLICATION_CONFIG="config/application.yml"
ensure_runtime_config_target "$SERVER_CONFIG"

if [[ ! -f "$APPLICATION_CONFIG" ]]; then
    printf '%s\n' "Run 'make setup' or 'make install' before 'make server-setup'." >&2
    exit 1
fi

if [[ -f "$SERVER_CONFIG" ]]; then
    read -r -p "Replace existing $SERVER_CONFIG? [y/N] " overwrite
    if [[ "$overwrite" != "y" && "$overwrite" != "Y" ]]; then
        printf '%s\n' "Server configuration was not changed."
        exit 0
    fi
fi

printf '%s\n' "Choose how JAVARA receives client requests:"
printf '%s\n' "  direct - ignore forwarded headers (secure default)"
printf '%s\n' "  proxy  - honor forwarded headers from the upstream proxy"
deployment_mode="$(read_setup_value 'Deployment mode (direct/proxy)' 'direct')"

case "$(printf '%s' "$deployment_mode" | tr '[:upper:]' '[:lower:]')" in
    direct)
        forwarded_strategy=none
        ;;
    proxy)
        printf '%s\n' \
            "Proxy mode honors forwarded headers but does not verify which proxy sent them." \
        "Use it only when the application port is private to your proxy and the proxy removes client-supplied forwarding headers and writes canonical values."
        proxy_acknowledged="$(read_setup_yes_no 'Enable forwarded-header handling?' 'N')"
        if [[ "$proxy_acknowledged" != "true" ]]; then
            printf '%s\n' "Server configuration was not changed."
            exit 0
        fi
        forwarded_strategy=framework
        ;;
    *)
        printf '%s\n' "Choose 'direct' or 'proxy'." >&2
        exit 1
        ;;
esac

ensure_runtime_config_imports "$APPLICATION_CONFIG" \
    optional:file:./config/server.yml

mkdir -p config
temp_file="$(mktemp "${SERVER_CONFIG}.XXXXXX")"
cat > "$temp_file" <<EOF
server:
  request:
    header:
      forwarded:
        strategy: ${forwarded_strategy}
EOF
commit_runtime_config "$temp_file" "$SERVER_CONFIG"

printf '\n%s\n' "Server configuration saved to $SERVER_CONFIG."
printf 'Forwarded-header strategy: %s\n' "$forwarded_strategy"
if [[ "$forwarded_strategy" == "framework" ]]; then
    printf '%s\n' \
        "Ensure the application port is private and the proxy overwrites forwarded headers."
fi
printf '%s\n' "Restart the application for changes to take effect."
