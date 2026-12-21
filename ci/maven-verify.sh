#!/bin/sh
# Runs "mvn verify" for each given module inside a Maven container.
# Code goes in with docker cp, not a bind mount: Jenkins runs in a container
# and talks to the host's Docker, so workspace paths do not exist on the host.
set -u
IMAGE="${MAVEN_IMAGE:-maven:3.9-eclipse-temurin-21}"
STATUS=0

for module in "$@"; do
  echo "== mvn verify: $module"
  # Host network: Testcontainers reaches the containers it starts (Postgres,
  # Ryuk) on their published ports via localhost. From the default bridge it
  # would go through the bridge gateway (172.17.0.1), which the host firewall
  # drops, and the integration tests time out ("Could not connect to Ryuk").
  CID=$(docker create \
    --network host \
    -v mailforge-maven-repo:/root/.m2 \
    -v /var/run/docker.sock:/var/run/docker.sock \
    -e TESTCONTAINERS_HOST_OVERRIDE="${TESTCONTAINERS_HOST_OVERRIDE:-localhost}" \
    -w /app "$IMAGE" mvn -B -ntp verify) || exit 1
  docker cp "$module/." "$CID":/app || { docker rm -f "$CID" >/dev/null; exit 1; }
  docker start -a "$CID"
  RC=$?
  rm -rf "$module/target/surefire-reports"
  mkdir -p "$module/target"
  docker cp "$CID":/app/target/surefire-reports "$module/target/" 2>/dev/null || true
  docker rm -f "$CID" >/dev/null 2>&1 || true
  [ "$RC" -ne 0 ] && STATUS=$RC
done

exit $STATUS
