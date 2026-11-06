#!/usr/bin/env bash
#
# Builds StonePortal and starts a local Paper dev server for in-game testing.
#
#   ./scripts/start.sh              build, then start
#   ./scripts/start.sh --no-build   start the existing jar
#   ./scripts/start.sh --clean      wipe the dev world and portal data first
#   ./scripts/start.sh --docker     build and run everything in Docker
#   ./scripts/start.sh --version=26.3 --memory=2G
#
# Console commands work as usual, e.g. "stoneportal list" or "stop".
#
# --docker needs neither a JDK nor Maven on the host: the jar is compiled in a
# Maven container and the server runs from itzg/minecraft-server via
# compose.yaml. Its data lives in run-docker/ and the console is served by
# "docker compose up" in the foreground.

set -euo pipefail

VERSION="26.3"
MEMORY="2G"
JAVA_REQUIRED=25
MAVEN_IMAGE="maven:3-eclipse-temurin-25"
BUILD=1
CLEAN=0
DOCKER=0
JAVA_BIN=""
JAVA_HOME_DIR=""

usage() {
    cat <<'EOF'
Builds StonePortal and starts a local Paper dev server for in-game testing.

  ./scripts/start.sh              build, then start
  ./scripts/start.sh --no-build   start the existing jar
  ./scripts/start.sh --clean      wipe the dev world and portal data first
  ./scripts/start.sh --docker     build and run everything in Docker
  ./scripts/start.sh --version=26.3 --memory=2G

Console commands work as usual, e.g. "stoneportal list" or "stop".
--docker needs no host JDK or Maven: the jar is built in a container.
EOF
}

for arg in "$@"; do
    case "$arg" in
        --no-build) BUILD=0 ;;
        --clean) CLEAN=1 ;;
        --docker) DOCKER=1 ;;
        --version=*) VERSION="${arg#*=}" ;;
        --memory=*) MEMORY="${arg#*=}" ;;
        -h|--help) usage; exit 0 ;;
        *) echo "Unknown option: $arg" >&2; usage; exit 1 ;;
    esac
done

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
RUN="$ROOT/run"
DOCKER_RUN="$ROOT/run-docker"

die() {
    echo "$1" >&2
    exit 1
}

java_major() {
    "$1" -version 2>&1 | awk -F'"' '/version/ { split($2, v, "."); print (v[1] == "1" ? v[2] : v[1]) }'
}

find_java() {
    if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
        JAVA_BIN="$JAVA_HOME/bin/java"
    elif command -v java >/dev/null 2>&1; then
        JAVA_BIN="$(command -v java)"
    fi

    if [ -z "$JAVA_BIN" ] || [ "$(java_major "$JAVA_BIN")" -lt "$JAVA_REQUIRED" ]; then
        for candidate in "$HOME"/.sdkman/candidates/java/*/bin/java; do
            [ -x "$candidate" ] || continue
            if [ "$(java_major "$candidate")" -ge "$JAVA_REQUIRED" ]; then
                JAVA_BIN="$candidate"
                break
            fi
        done
    fi

    if [ -z "$JAVA_BIN" ] || [ "$(java_major "$JAVA_BIN")" -lt "$JAVA_REQUIRED" ]; then
        die "Paper $VERSION needs Java $JAVA_REQUIRED. Install a JDK $JAVA_REQUIRED and set JAVA_HOME, or use --docker."
    fi
    JAVA_HOME_DIR="$(cd "$(dirname "$JAVA_BIN")/.." && pwd)"
    echo "Java:   $JAVA_BIN"
}

build_host() {
    local maven=""
    if command -v mvn >/dev/null 2>&1; then
        maven="mvn"
    elif [ -x "$ROOT/mvnw" ]; then
        maven="$ROOT/mvnw"
    elif [ -x "$HOME/.sdkman/candidates/maven/current/bin/mvn" ]; then
        maven="$HOME/.sdkman/candidates/maven/current/bin/mvn"
    fi
    if [ -z "$maven" ]; then
        die "Maven not found. Install Maven, use --docker, or use --no-build."
    fi
    echo "Building StonePortal..."
    ( cd "$ROOT" && JAVA_HOME="$JAVA_HOME_DIR" "$maven" -B -q clean package )
}

build_docker() {
    local repo="${HOME}/.m2/repository"
    mkdir -p "$repo"
    echo "Building StonePortal in $MAVEN_IMAGE (no host JDK needed)..."
    docker run --rm \
        --user "$(id -u):$(id -g)" \
        -e HOME=/tmp \
        -e MAVEN_CONFIG=/tmp/.maven \
        -v "$ROOT":/project \
        -v "$repo":/m2 \
        -w /project \
        "$MAVEN_IMAGE" mvn -B -q -Dmaven.repo.local=/m2 clean package
}

find_jar() {
    JAR=""
    for candidate in "$ROOT"/target/StonePortal-*.jar; do
        if [ -f "$candidate" ]; then
            JAR="$candidate"
        fi
    done
    if [ -z "$JAR" ]; then
        die "No jar in $ROOT/target. Run without --no-build first."
    fi
}

local_ip() {
    local candidate
    if command -v ip >/dev/null 2>&1; then
        candidate="$(ip -4 route get 1.1.1.1 2>/dev/null \
            | awk '{ for (i = 1; i <= NF; i++) if ($i == "src") { print $(i + 1); exit } }')"
        if [ -n "$candidate" ]; then
            printf '%s' "$candidate"
            return
        fi
    fi
    for candidate in $(hostname -I 2>/dev/null); do
        case "$candidate" in
            127.*|169.254.*|*:*) continue ;;
            192.168.*|10.*) printf '%s' "$candidate"; return ;;
        esac
    done
    for candidate in $(hostname -I 2>/dev/null); do
        case "$candidate" in
            127.*|169.254.*|*:*) continue ;;
        esac
        printf '%s' "$candidate"
        return
    done
}

server_port() {
    if [ -f "$RUN/server.properties" ]; then
        local port
        port="$(awk -F= '/^server-port=/ { print $2; exit }' "$RUN/server.properties")"
        if [ -n "$port" ]; then
            printf '%s' "$port"
            return
        fi
    fi
    printf '%s' "${SERVER_PORT:-25565}"
}

banner() {
    local port="$1"
    local ip
    ip="$(local_ip)"
    echo "============================================================"
    echo " StonePortal dev server"
    echo "   Paper $VERSION   memory $MEMORY   $(basename "$JAR")"
    if [ -n "$ip" ]; then
        echo "   LAN     $ip:$port   (players on your network join this)"
    else
        echo "   LAN     no IPv4 address found"
    fi
    echo "   Local   localhost:$port"
    echo "============================================================"
}

COMPOSE=""
if [ "$DOCKER" -eq 1 ]; then
    if ! command -v docker >/dev/null 2>&1; then
        die "Docker not found. Install Docker or run without --docker."
    fi
    if docker compose version >/dev/null 2>&1; then
        COMPOSE="docker compose"
    elif command -v docker-compose >/dev/null 2>&1; then
        COMPOSE="docker-compose"
    else
        die "Docker Compose not found. Install the compose plugin or run without --docker."
    fi
fi

if [ "$BUILD" -eq 1 ]; then
    if [ "$DOCKER" -eq 1 ]; then
        build_docker
    else
        find_java
        build_host
    fi
fi

find_jar

if [ "$DOCKER" -eq 1 ]; then
    if [ "$CLEAN" -eq 1 ]; then
        echo "Removing Docker dev world and portal data..."
        rm -rf "$DOCKER_RUN/world" "$DOCKER_RUN/world_nether" "$DOCKER_RUN/world_the_end" \
            "$DOCKER_RUN/plugins/StonePortal"
    fi

    mkdir -p "$DOCKER_RUN/plugins"
    rm -f "$DOCKER_RUN/plugins"/StonePortal-*.jar
    cp "$JAR" "$DOCKER_RUN/plugins/"
    banner "${SERVER_PORT:-25565}"
    echo "Data:    $DOCKER_RUN"
    echo "Console: Ctrl+C stops the server, 'docker compose exec stoneportal rcon-cli list' works detached."
    export MC_VERSION="$VERSION"
    export MC_MEMORY="$MEMORY"
    cd "$ROOT"
    exec $COMPOSE -f "$ROOT/compose.yaml" up
fi

if [ -z "$JAVA_BIN" ]; then
    find_java
fi

mkdir -p "$RUN/plugins"

PAPER="$RUN/paper.jar"
STAMP="$RUN/.paper-version"
if [ ! -f "$PAPER" ] || [ "$(cat "$STAMP" 2>/dev/null || true)" != "$VERSION" ]; then
    echo "Downloading Paper $VERSION..."
    API="https://fill.papermc.io/v3/projects/paper/versions/$VERSION/builds"
    if ! JSON="$(curl -fsSL --max-time 30 "$API")"; then
        echo "Could not reach the Paper download API." >&2
        exit 1
    fi
    URL="$(printf '%s' "$JSON" | grep -o 'https://fill-data[^"]*\.jar' | head -n 1 || true)"
    if [ -z "$URL" ]; then
        echo "No Paper build found for version $VERSION." >&2
        exit 1
    fi
    if ! curl -fsSL --retry 2 -o "$PAPER.part" "$URL"; then
        echo "Download failed: $URL" >&2
        exit 1
    fi
    mv "$PAPER.part" "$PAPER"
    printf '%s' "$VERSION" > "$STAMP"
fi

if [ ! -f "$RUN/eula.txt" ]; then
    {
        echo "# Running this dev server means you accept the Minecraft EULA: https://aka.ms/MinecraftEULA"
        echo "eula=true"
    } > "$RUN/eula.txt"
fi

if [ ! -f "$RUN/server.properties" ]; then
    cat > "$RUN/server.properties" <<'EOF'
online-mode=false
spawn-protection=0
view-distance=6
simulation-distance=6
level-name=world
motd=StonePortal dev server
EOF
fi

if [ "$CLEAN" -eq 1 ]; then
    echo "Removing dev world and portal data..."
    rm -rf "$RUN/world" "$RUN/world_nether" "$RUN/world_the_end" "$RUN/plugins/StonePortal"
fi

rm -f "$RUN/plugins"/StonePortal-*.jar
cp "$JAR" "$RUN/plugins/"
banner "$(server_port)"
echo "World:  $RUN/world"
echo "Tip:    type 'stoneportal list' or 'help' in this console."

cd "$RUN"
exec "$JAVA_BIN" -Xms512M -Xmx"$MEMORY" -jar paper.jar --nogui
