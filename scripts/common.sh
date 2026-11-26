#!/usr/bin/env bash
# Shared helpers for the demo scripts
GATEWAY="${GATEWAY:-http://localhost:8080}"
NS=petcare

c_title() { printf "\n\033[1;35m==== %s ====\033[0m\n" "$*"; }
c_step()  { printf "\n\033[1;36m>> %s\033[0m\n" "$*"; }
c_ok()    { printf "\033[1;32m✔ %s\033[0m\n" "$*"; }
c_warn()  { printf "\033[1;33m! %s\033[0m\n" "$*"; }

# json '["token"]'  -> extract a field from JSON on stdin
json() { python3 -c "import sys,json; print(json.load(sys.stdin)$1)"; }

# call METHOD PATH [BODY]  -> prints "HTTP <code>" and pretty JSON; sets $BODY and $CODE
call() {
  local method=$1 upath=$2 data=${3:-}
  local args=(-s -o /tmp/petcare_resp -w "%{http_code}" -X "$method" "$GATEWAY$upath" -H "Content-Type: application/json")
  [[ -n "${TOKEN:-}" ]] && args+=(-H "Authorization: Bearer $TOKEN")
  [[ -n "$data" ]] && args+=(-d "$data")
  CODE=$(curl "${args[@]}")
  BODY=$(cat /tmp/petcare_resp)
  printf "\033[2m%s %s\033[0m -> HTTP \033[1m%s\033[0m\n" "$method" "$upath" "$CODE"
  echo "$BODY" | python3 -m json.tool 2>/dev/null | head -${LINES_SHOWN:-25} || echo "$BODY"
}

require_gateway() {
  if ! curl -s -o /dev/null "$GATEWAY/actuator/health"; then
    echo "API gateway not reachable at $GATEWAY"
    echo "Run in another terminal:  kubectl port-forward -n $NS svc/api-gateway 8080:8080"
    exit 1
  fi
  # Pods can be "ready" a few seconds before the gateway has learnt about them from Eureka.
  # Wait until every route answers with something other than 503.
  local t
  t=$(curl -s -X POST "$GATEWAY/api/auth/login" -H "Content-Type: application/json" \
      -d '{"email":"admin@petcare.com","password":"admin123"}' | json '["token"]' 2>/dev/null)
  for route in /api/users/me /api/caretakers /api/bookings /api/notifications; do
    for i in $(seq 1 30); do
      [[ "$(curl -s -o /dev/null -w '%{http_code}' "$GATEWAY$route" -H "Authorization: Bearer $t")" != "503" ]] && break
      [[ $i == 1 ]] && echo "waiting for $route to become routable..."
      sleep 4
    done
  done
}

future_time() { python3 -c "import datetime as d; print((d.datetime.now()+d.timedelta(days=${1:-2})).replace(microsecond=0,second=0).isoformat())"; }

login_demo_user() {
  local email="${1:-demo.owner@petcare.com}"
  TOKEN=""
  curl -s -o /dev/null -X POST "$GATEWAY/api/auth/register" -H "Content-Type: application/json" \
    -d "{\"name\":\"Demo Owner\",\"email\":\"$email\",\"password\":\"demo123\",\"phone\":\"9876543210\"}"
  TOKEN=$(curl -s -X POST "$GATEWAY/api/auth/login" -H "Content-Type: application/json" \
    -d "{\"email\":\"$email\",\"password\":\"demo123\"}" | json '["token"]')
  export TOKEN
}

# wait_ready DEPLOYMENT  -> blocks until the deployment really has a Ready pod
# (kubectl rollout status can return too early right after scaling 0 -> 1)
wait_ready() {
  for i in $(seq 1 60); do
    [[ "$(kubectl get deploy "$1" -n $NS -o jsonpath='{.status.readyReplicas}')" == "1" ]] && return 0
    sleep 4
  done
  return 1
}

# wait_route PATH  -> blocks until the gateway answers 200 twice in a row
# (Eureka + the gateway's circuit breaker need a few seconds to notice a recovered service)
wait_route() {
  local ok=0
  for i in $(seq 1 45); do
    if [[ "$(curl -s -o /dev/null -w '%{http_code}' "$GATEWAY$1" -H "Authorization: Bearer $TOKEN")" == "200" ]]; then
      ok=$((ok + 1)); [[ $ok -ge 2 ]] && return 0
    else
      ok=0
    fi
    sleep 4
  done
  return 1
}
