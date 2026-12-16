detect_install_platform() {
    local os=$1
    local distro_id=$2
    local distro_like=$3
    local version_id=$4
    local distro_like_lower like
    local -a distro_like_words=()

    distro_id="$(printf '%s' "$distro_id" | tr '[:upper:]' '[:lower:]')"
    case "$os" in
        Darwin)
            printf '%s\n' "macos"
            ;;
        Linux)
            case "$distro_id" in
                debian)
                    printf '%s\n' "debian"
                    ;;
                ubuntu)
                    if [[ ! "$version_id" =~ ^([0-9]{2})\.([0-9]{2})(\.[0-9]+)?$ ]]; then
                        printf '%s\n' "Automatic installation is supported only on Ubuntu LTS releases." >&2
                        return 1
                    fi
                    if [[ "${BASH_REMATCH[2]}" != "04" ]] \
                            || (( 10#${BASH_REMATCH[1]} % 2 != 0 )); then
                        printf '%s\n' "Automatic installation is supported only on Ubuntu LTS releases." >&2
                        return 1
                    fi
                    printf '%s\n' "ubuntu"
                    ;;
                linuxmint)
                    distro_like_lower="$(printf '%s' "$distro_like" | tr '[:upper:]' '[:lower:]')"
                    read -r -a distro_like_words <<< "$distro_like_lower"
                    for like in "${distro_like_words[@]}"; do
                        if [[ "$like" == "ubuntu" || "$like" == "debian" ]]; then
                            printf '%s\n' "linuxmint"
                            return 0
                        fi
                    done
                    printf '%s\n' "Automatic installation is not configured for this Linux Mint base." >&2
                    return 1
                    ;;
                *)
                    printf 'Automatic installation is not configured for Linux distribution "%s".\n' \
                        "${distro_id:-unknown}" >&2
                    printf '%s\n' "Install Docker Engine with Compose v2 and JDK 25 manually, then rerun 'make install'." >&2
                    return 1
                    ;;
            esac
            ;;
        *)
            printf 'Automatic installation is not configured for operating system "%s".\n' \
                "${os:-unknown}" >&2
            printf '%s\n' "Install Docker Engine with Compose v2 and JDK 25 manually, then rerun 'make install'." >&2
            return 1
            ;;
    esac
}

apt_package_available() {
    local package=$1
    local candidate
    candidate="$(apt-cache policy "$package" 2>/dev/null \
        | awk '$1 == "Candidate:" { print $2; exit }')" || return 1
    [[ -n "$candidate" && "$candidate" != "(none)" ]]
}

select_apt_package() {
    local description=$1
    shift
    local package

    for package in "$@"; do
        if apt_package_available "$package"; then
            printf '%s\n' "$package"
            return 0
        fi
    done
    printf 'No APT candidate is available for %s (tried: %s).\n' \
        "$description" "$*" >&2
    return 1
}

install_prerequisites_for_platform() {
    local os=$1
    local distro_id=$2
    local distro_like=$3
    local version_id=$4
    local platform docker_package compose_package jdk_package

    platform="$(detect_install_platform "$os" "$distro_id" "$distro_like" "$version_id")" || return 1

    case "$platform" in
        macos)
            if ! command -v brew >/dev/null 2>&1; then
                printf '%s\n' "Homebrew is required to automate macOS dependency installation." >&2
                printf '%s\n' "Install Homebrew from https://brew.sh, then run 'make install' again." >&2
                return 1
            fi
            brew install openjdk@25 || return 1
            brew install --cask docker || return 1
            ;;
        debian|ubuntu|linuxmint)
            if [[ "$platform" == "linuxmint" ]]; then
                printf '%s\n' "Linux Mint installation is best-effort; using its Ubuntu/Debian APT base." >&2
            fi
            run_as_admin apt-get update || return 1
            if apt_package_available docker.io \
                    && apt_package_available docker-compose-v2; then
                docker_package=docker.io
                compose_package=docker-compose-v2
            elif apt_package_available docker-ce \
                    && apt_package_available docker-compose-plugin; then
                docker_package=docker-ce
                compose_package=docker-compose-plugin
            else
                printf '%s\n' "No compatible APT package pair for Docker Engine and Compose v2 is available." >&2
                printf '%s\n' "Configure a supported APT repository or install Docker Engine with Compose v2 manually, then rerun 'make install'." >&2
                return 1
            fi
            jdk_package="$(select_apt_package "JDK 25" openjdk-25-jdk openjdk-25-jdk-headless)" || {
                printf '%s\n' "Configure an APT repository that provides JDK 25 (including javac), or install a JDK 25+ manually, then rerun 'make install'." >&2
                return 1
            }
            if ! run_as_admin apt-get install -y \
                    "$docker_package" "$compose_package" "$jdk_package"; then
                printf '%s\n' "APT installation failed; package changes may be partial. Review the APT output before retrying." >&2
                return 1
            fi
            if (( EUID != 0 )) && ! id -nG | tr ' ' '\n' | grep -Fxq docker; then
                printf '%s\n' "The current user may not have direct Docker socket access. The installer will use sudo when available." >&2
                printf '%s\n' "Adding a user to the docker group grants root-equivalent privileges and requires a new login session." >&2
            fi
            ;;
    esac
}

install_prerequisites() {
    local os
    os="$(uname -s)"

    if [[ "$os" == "Linux" ]]; then
        if [[ ! -r /etc/os-release ]]; then
            printf '%s\n' "Cannot identify this Linux distribution. Install prerequisites manually." >&2
            return 1
        fi
        # shellcheck disable=SC1091
        (
            . /etc/os-release
            install_prerequisites_for_platform \
                "$os" "${ID:-}" "${ID_LIKE:-}" "${VERSION_ID:-}"
        )
        return
    fi

    install_prerequisites_for_platform "$os" "" "" ""
}
