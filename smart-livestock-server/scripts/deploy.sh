#!/usr/bin/env bash
set -euo pipefail

# Deploy script for smart-livestock-server dev/test environments
# Usage: ./scripts/deploy.sh <dev|test>

ENV="${1:-}"
REMOTE="agentic@172.22.1.123"
REMOTE_DIR="~/smart-livestock-server"

case "$ENV" in
  dev)
    COMPOSE_FILE="docker-compose.dev.yml"
    PROJECT="sl-dev"
    ENV_FILE=".env.dev"
    ;;
  test)
    COMPOSE_FILE="docker-compose.test.yml"
    PROJECT="smart-livestock-server"
    ENV_FILE=".env"
    ;;
  *)
    echo "Usage: $0 <dev|test>"
    exit 1
    ;;
esac

# Resolve repo root (parent of scripts/)
cd "$(dirname "$0")/.."

./scripts/check-env.sh "$ENV"

# Issue #81: the dev/test nginx now terminates TLS on 443 with the
# self-signed intranet certificate. Generate it (3650-day validity) before
# the rsync so it lands on the deploy host for the compose volume mount.
if [ ! -f secrets/certs/fullchain.pem ] || [ ! -f secrets/certs/privkey.pem ]; then
  echo "==> [0/5] Generating self-signed intranet TLS certificate..."
  ./infrastructure/nginx/gen-dev-cert.sh
fi

echo "==> [1/5] Building JAR (skip tests)..."
./gradlew bootJar -x test

# Clean old JARs locally — keep only the latest one.
# Without this, rsync transfers 8+ GB of accumulated old JARs every deploy.
echo "==> [1.5] Cleaning old JARs..."
cd build/libs && ls -t smart-livestock-server-*.jar 2>/dev/null | tail -n +2 | xargs -r rm -f && cd ../..

echo "==> [2/5] Syncing code to remote ($ENV)..."
# --delete keeps the remote tree identical to local: stale files deleted from
# git previously survived here and leaked into release jars (839 incident,
# 2026-11-02 — LoggingSignalOutboxEventPublisher shipped as a duplicate bean).
# Excluded paths are protected from --delete by their --exclude entries.
rsync -avz --delete \
  --exclude='.git' \
  --exclude='.gradle' \
  --exclude='node_modules' \
  --exclude='build/classes/' \
  --exclude='build/resources/' \
  --exclude='build/generated/' \
  --exclude='build/reports/' \
  --exclude='build/tmp/' \
  --exclude='build/test-results/' \
  --exclude='.env' \
  --exclude='.env.dev' \
  --exclude='._*' \
  --exclude='nohup.out' \
  --exclude='frontend/' \
  . "$REMOTE:$REMOTE_DIR/"

# frontend/ is the gitignored Flutter web build (~207MB), present only in
# checkouts that have built it — worktrees lack it. A worktree deploy used to
# wipe the remote copy via --delete and the nginx image build then failed on
# `COPY frontend` (NIX-369 incident, 2026-11-06). It is excluded above to keep
# --delete from touching it, and synced here explicitly only when a local copy
# exists, so UI updates from full checkouts keep flowing.
if [ -d frontend ]; then
  echo "==> [2.5/5] Syncing frontend build..."
  rsync -az --delete frontend/ "$REMOTE:$REMOTE_DIR/frontend/"
fi

echo "==> [3/5] Cleaning old JARs on remote..."
ssh "$REMOTE" "cd $REMOTE_DIR/build/libs && ls -t smart-livestock-server-*.jar 2>/dev/null | tail -n +2 | xargs -r rm -f"

echo "==> [4/5] Building and starting $ENV stack..."
ssh "$REMOTE" "cd $REMOTE_DIR && docker compose --env-file $ENV_FILE -f $COMPOSE_FILE -p $PROJECT build app ai-platform nginx && docker compose --env-file $ENV_FILE -f $COMPOSE_FILE -p $PROJECT up -d"

# Frontend entry guard (lessons-learned #28): `COPY frontend /usr/share/nginx/html`
# only overwrites files that exist in the build output. When the web build misses
# index.html (transient mount/build fault), nginx:alpine's default welcome page
# stays in the image: "/" answers 200 with a tiny body, the API stays healthy, and
# only the login page disappears. main.dart.js alone cannot catch that.
echo "==> [4.1/5] Injecting TLS certs into named volume (Issue #81)..."
# Snap Docker cannot bind-mount host paths (they materialize as empty dirs),
# so the self-signed intranet cert is docker-cp'd into the nginx cert volume.
CERT_VOL="$PROJECT-nginx-certs"
# docker cp cannot target a named volume on this snap docker build, so the PEMs
# are streamed through stdin into a helper container that mounts the volume.
ssh "$REMOTE" "docker volume create $CERT_VOL >/dev/null" && \
  ssh "$REMOTE" "docker run -i --rm -v $CERT_VOL:/certs alpine:3.19 sh -c 'cat > /certs/fullchain.pem'" < secrets/certs/fullchain.pem && \
  ssh "$REMOTE" "docker run -i --rm -v $CERT_VOL:/certs alpine:3.19 sh -c 'cat > /certs/privkey.pem'" < secrets/certs/privkey.pem && \
  ssh "$REMOTE" "cd $REMOTE_DIR && docker compose --env-file $ENV_FILE -f $COMPOSE_FILE -p $PROJECT restart nginx"

echo "==> [4.2/5] Verifying frontend entry..."
./scripts/verify-web-entry.sh "$ENV"

echo "==> [4.5/5] Syncing tileserver data to named volume..."
# Snap Docker cannot bind-mount paths under /data/agentic, so we sync the
# project's mbtiles + config.json into the named volume after compose up.
ssh "$REMOTE" "cd $REMOTE_DIR && \
  TILE_CTR=\$(docker compose --env-file $ENV_FILE -f $COMPOSE_FILE -p $PROJECT ps -q tileserver) && \
  docker cp infrastructure/tileserver/data/. \$TILE_CTR:/data/ && \
  docker exec -u root \$TILE_CTR sh -c 'chmod -R a+rX /data && rm -f /data/._* && rm -f /data/*-shm /data/*-wal' && \
  docker restart \$TILE_CTR"

echo "==> [5/5] Pruning dangling images..."
ssh "$REMOTE" "docker image prune -f"

echo ""
echo "==> Deploy complete. $ENV stack is running."
if [ "$ENV" = "dev" ]; then
  echo "    Health check: curl -k https://172.22.1.123:19443/api/v1/actuator/health"
  echo "    (port 19080 only 308-redirects to HTTPS — Issue #81)"
else
  echo "    Health check: curl -k https://172.22.1.123:18443/api/v1/actuator/health"
  echo "    (port 18080 only 308-redirects to HTTPS — Issue #81)"
fi
