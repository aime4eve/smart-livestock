#!/usr/bin/env bash
# P1-T3c (issue #78): run the site backfill against a snapshot of the test DB.
# Opt-in; not part of the normal CI gate.
#
#   1. pg_dump the six tables the backfill needs (data only, INSERTs)
#   2. rsync the current worktree to the 123 testbed
#   3. run FenceSiteMigrationSnapshotIT, which restores the dump into a fresh
#      Testcontainers PostgreSQL and applies the remaining Flyway migrations
set -euo pipefail

HOST="172.22.1.123"
BASE="/data/agentic/ci-testbed"
LOCAL_ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DUMP="$BASE/fence-site-snapshot.sql"
DB_CONTAINER="${DB_CONTAINER:-sl-dev-postgres-1}"
DB_NAME="${DB_NAME:-smart_livestock}"

echo "━━━ dump $DB_CONTAINER/$DB_NAME → $HOST:$DUMP ━━━"
ssh "$HOST" "docker exec $DB_CONTAINER pg_dump -U postgres -d $DB_NAME \
  --data-only --inserts --disable-triggers \
  --table=tenants --table=farms --table=fences --table=livestock \
  --table=devices --table=installations > $DUMP"

echo "━━━ rsync source ━━━"
rsync -az --delete \
  --exclude 'build/' --exclude '.gradle/' --exclude 'bin/' --exclude '._*' \
  "$LOCAL_ROOT/smart-livestock-server/" "$HOST:$BASE/smart-livestock-server/"
rsync -az --delete --exclude 'build/' --exclude '._*' \
  "$LOCAL_ROOT/license-issuer/" "$HOST:$BASE/license-issuer/"

echo "━━━ run FenceSiteMigrationSnapshotIT ━━━"
ssh "$HOST" "cd $BASE/smart-livestock-server && \
  SNAPSHOT_SQL=$DUMP GRADLE_USER_HOME=$BASE/.gradle-home \
  ./gradlew test --tests 'FenceSiteMigrationSnapshotIT'"
