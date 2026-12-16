#!/usr/bin/env bash
set -euo pipefail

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

if ! command -v docker >/dev/null 2>&1; then
    printf '%s\n' "Docker CLI was not found. Install Docker Engine and Compose v2 first." >&2
    exit 1
fi

if docker_command_with_timeout docker info >/dev/null 2>&1; then
    exec docker compose "$@"
fi

if (( EUID == 0 )); then
    printf '%s\n' "Docker daemon is not reachable. Check its status and the configured DOCKER_HOST/DOCKER_CONTEXT." >&2
    exit 1
fi

if command -v sudo >/dev/null 2>&1; then
    if sudo -n -v >/dev/null 2>&1; then
        :
    elif [[ -n "${SUDO_ASKPASS:-}" ]] && sudo -A -v >/dev/null; then
        :
    elif [[ -t 0 && -t 2 ]]; then
        if ! sudo -v >/dev/null; then
            printf '%s\n' "Could not authenticate with sudo to access the Docker daemon." >&2
            exit 1
        fi
    else
        printf '%s\n' "Docker requires sudo access, but no interactive terminal is available." >&2
        printf '%s\n' "Run this command from a terminal or grant the current user Docker socket access." >&2
        exit 1
    fi
    compose_environment=()
    [[ -n "${COMPOSE_FILE:-}" ]] \
        && compose_environment+=("COMPOSE_FILE=$COMPOSE_FILE")
    [[ -n "${COMPOSE_PROJECT_NAME:-}" ]] \
        && compose_environment+=("COMPOSE_PROJECT_NAME=$COMPOSE_PROJECT_NAME")
    [[ -n "${COMPOSE_PROFILES:-}" ]] \
        && compose_environment+=("COMPOSE_PROFILES=$COMPOSE_PROFILES")
    [[ -n "${COMPOSE_ENV_FILES:-}" ]] \
        && compose_environment+=("COMPOSE_ENV_FILES=$COMPOSE_ENV_FILES")
    [[ -n "${COMPOSE_PATH_SEPARATOR:-}" ]] \
        && compose_environment+=("COMPOSE_PATH_SEPARATOR=$COMPOSE_PATH_SEPARATOR")
    [[ -n "${DOCKER_HOST:-}" ]] \
        && compose_environment+=("DOCKER_HOST=$DOCKER_HOST")
    [[ -n "${DOCKER_CONTEXT:-}" ]] \
        && compose_environment+=("DOCKER_CONTEXT=$DOCKER_CONTEXT")
    [[ -n "${DOCKER_CONFIG:-}" ]] \
        && compose_environment+=("DOCKER_CONFIG=$DOCKER_CONFIG")
    [[ -n "${DOCKER_TLS_VERIFY:-}" ]] \
        && compose_environment+=("DOCKER_TLS_VERIFY=$DOCKER_TLS_VERIFY")
    [[ -n "${DOCKER_CERT_PATH:-}" ]] \
        && compose_environment+=("DOCKER_CERT_PATH=$DOCKER_CERT_PATH")
    [[ -n "${DOCKER_API_VERSION:-}" ]] \
        && compose_environment+=("DOCKER_API_VERSION=$DOCKER_API_VERSION")
    exec sudo env "${compose_environment[@]}" docker compose "$@"
fi

printf '%s\n' "Docker daemon is unavailable or inaccessible; install sudo or grant access to the Docker socket." >&2
exit 1
