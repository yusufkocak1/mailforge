#!/bin/sh
# Type check and unit tests for the panel inside a Node container.
set -u
DIR="${1:-frontend}"
IMAGE="${NODE_IMAGE:-node:22-alpine}"

CID=$(docker create -w /app "$IMAGE" sh -c "npm ci --no-audit --no-fund && npm run typecheck && npm test") || exit 1
docker cp "$DIR/." "$CID":/app || { docker rm -f "$CID" >/dev/null; exit 1; }
docker start -a "$CID"
RC=$?
docker rm -f "$CID" >/dev/null 2>&1 || true
exit $RC
