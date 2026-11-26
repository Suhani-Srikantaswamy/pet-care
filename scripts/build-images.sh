#!/usr/bin/env bash
# Builds all jars with Maven and then builds Docker images INSIDE minikube's Docker daemon
# (so the Deployments can use imagePullPolicy: Never - no registry needed).
set -euo pipefail
cd "$(dirname "$0")/.."

if /usr/libexec/java_home -v 17 >/dev/null 2>&1; then export JAVA_HOME=$(/usr/libexec/java_home -v 17); fi

echo ">> Running tests and packaging jars"
mvn -B -q clean package

# Only public base images are pulled; an empty docker config avoids broken
# "docker-credential-desktop" helper errors on some Macs.
export DOCKER_CONFIG="$(mktemp -d)"; echo '{}' > "$DOCKER_CONFIG/config.json"

echo ">> Pointing docker CLI at minikube"
eval "$(minikube -p minikube docker-env)"

for svc in discovery-service api-gateway user-service caretaker-service booking-service notification-service; do
  echo ">> docker build petcare/$svc:1.0"
  docker build -q -t "petcare/$svc:1.0" "$svc"
done
docker images | grep petcare/
