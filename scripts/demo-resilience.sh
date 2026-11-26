#!/usr/bin/env bash
# RESILIENCE DEMO: one service goes down while the others keep answering.
#  Part A - caretaker-service DOWN:
#     * gateway circuit breaker returns a friendly 503 for /api/caretakers
#     * user-service, booking-service, notification-service still answer 200
#     * booking-service's own circuit breaker falls back -> booking accepted as PENDING_VERIFICATION (202)
#     * when caretaker-service is back, the pending booking is auto-confirmed + notification sent
#  Part B - notification-service DOWN:
#     * bookings still succeed (async decoupling); events wait in the durable RabbitMQ queue
#     * when it comes back the queued notifications are delivered
set -uo pipefail
source "$(dirname "$0")/common.sh"
require_gateway
login_demo_user
LINES_SHOWN=8

call POST /api/pets '{"name":"Kitty","species":"Cat","age":2}' >/dev/null
PET_ID=$(echo "$BODY" | json '["id"]')

c_title "PART A - take caretaker-service DOWN"
kubectl scale deployment caretaker-service -n $NS --replicas=0
kubectl wait --for=delete pod -l app=caretaker-service -n $NS --timeout=60s 2>/dev/null || true
kubectl get pods -n $NS -l tier=backend
sleep 3

c_step "caretaker-service -> gateway circuit-breaker fallback"
call GET /api/caretakers
c_step "Other services still answer"
call GET /api/users/me
call GET /api/pets
call GET /api/bookings
call GET /api/notifications

c_step "Create a booking while caretaker-service is down (booking-service circuit breaker fallback)"
call POST /api/bookings "{\"petId\":$PET_ID,\"caretakerId\":1,\"startTime\":\"$(future_time $((RANDOM % 300 + 5)))\",\"hours\":2}"
PENDING_ID=$(echo "$BODY" | json '["id"]')
if [[ "$CODE" == "202" ]]; then c_ok "Booking #$PENDING_ID accepted as PENDING_VERIFICATION instead of failing"
else c_warn "Expected 202, got $CODE"; fi

c_step "More bookings while it is still down -> failures pile up and the circuit breaker trips OPEN"
for CT in 2 5; do
  call POST /api/bookings "{\"petId\":$PET_ID,\"caretakerId\":$CT,\"startTime\":\"$(future_time $((RANDOM % 300 + 5)))\",\"hours\":1}" >/dev/null
  echo "  booking with caretaker $CT -> HTTP $CODE ($(echo "$BODY" | json '["status"]' 2>/dev/null))"
done

c_step "booking-service circuit breaker state (Resilience4j actuator)"
cb_state() {
  kubectl get --raw "/api/v1/namespaces/$NS/services/booking-service:8083/proxy/actuator/circuitbreakers" 2>/dev/null \
    | python3 -c "import sys,json; c=json.load(sys.stdin)['circuitBreakers']['caretakerService']; print(c['state'], c['failedCalls'], c['notPermittedCalls'], c['failureRate'])"
}
read -r CB_STATE CB_FAILED CB_BLOCKED CB_RATE <<< "$(cb_state)"
echo "  state=$CB_STATE  failedCalls=$CB_FAILED  failureRate=$CB_RATE  notPermittedCalls=$CB_BLOCKED"
if [[ "$CB_STATE" == "OPEN" ]]; then
  c_ok "Circuit is OPEN - calls to caretaker-service are short-circuited straight to the fallback"
  call POST /api/bookings "{\"petId\":$PET_ID,\"caretakerId\":3,\"startTime\":\"$(future_time $((RANDOM % 300 + 5)))\",\"hours\":1}" >/dev/null
  read -r CB_STATE CB_FAILED CB_BLOCKED CB_RATE <<< "$(cb_state)"
  echo "  one more booking -> HTTP $CODE, notPermittedCalls now $CB_BLOCKED (no network call was even attempted)"
else
  c_warn "Circuit breaker is $CB_STATE (expected OPEN)"
fi

c_title "Bring caretaker-service back UP"
kubectl scale deployment caretaker-service -n $NS --replicas=1
wait_ready caretaker-service && c_ok "caretaker-service pod is Ready"
echo "Waiting for Eureka registration + automatic re-verification of pending bookings..."
for i in $(seq 1 24); do
  STATUS=$(curl -s "$GATEWAY/api/bookings/$PENDING_ID" -H "Authorization: Bearer $TOKEN" | json '["status"]' 2>/dev/null)
  [[ "$STATUS" == "CONFIRMED" ]] && break
  sleep 5
done
call GET /api/bookings/$PENDING_ID
if [[ "$STATUS" == "CONFIRMED" ]]; then c_ok "Pending booking was automatically CONFIRMED after recovery"
else c_warn "Booking still $STATUS - re-verification runs every 20s, check again shortly"; fi
wait_route /api/caretakers
call GET /api/caretakers
[[ "$CODE" == "200" ]] && c_ok "caretaker-service answering again through the gateway"

c_title "PART B - take notification-service DOWN"
kubectl scale deployment notification-service -n $NS --replicas=0
kubectl wait --for=delete pod -l app=notification-service -n $NS --timeout=60s 2>/dev/null || true
sleep 3
call GET /api/notifications
c_step "Bookings still work - the event is queued in RabbitMQ"
call POST /api/bookings "{\"petId\":$PET_ID,\"caretakerId\":2,\"startTime\":\"$(future_time $((RANDOM % 300 + 5)))\",\"hours\":1}"
QUEUED_ID=$(echo "$BODY" | json '["id"]')
kubectl exec -n $NS deploy/rabbitmq -- rabbitmqctl list_queues name messages 2>/dev/null

c_title "Bring notification-service back UP"
kubectl scale deployment notification-service -n $NS --replicas=1
wait_ready notification-service && c_ok "notification-service pod is Ready"
echo "Waiting for Eureka + gateway to route to the new instance..."
wait_route /api/notifications
LINES_SHOWN=30 call GET /api/notifications
if [[ "$CODE" == "200" ]] && echo "$BODY" | grep -q "Booking #$QUEUED_ID"; then
  c_ok "Queued event for booking #$QUEUED_ID was delivered after recovery - no notification lost"
else
  c_warn "notification-service not reachable yet or event missing - re-run: curl the /api/notifications endpoint"
fi
