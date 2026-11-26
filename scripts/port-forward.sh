#!/usr/bin/env bash
# Opens the platform on your Mac and keeps the tunnels alive (auto-reconnects if a pod restarts).
#   Web app / API gateway : http://localhost:8080
#   Eureka dashboard      : http://localhost:8761
#   RabbitMQ console      : http://localhost:15672   (petcare / petcare123)
# Stop with Ctrl+C.
set -uo pipefail
NS=petcare

forward() {   # forward <service> <local:remote>
  while true; do
    kubectl port-forward -n "$NS" "svc/$1" "$2" >/dev/null 2>&1
    sleep 2   # tunnel dropped (pod restarted / cluster busy) -> reconnect
  done
}

trap 'kill 0' INT TERM EXIT
forward api-gateway       8080:8080 &
forward discovery-service 8761:8761 &
forward rabbitmq          15672:15672 &

sleep 3
echo "Pet-Care platform:"
echo "  Web app          http://localhost:8080   (admin: admin@petcare.com / admin123)"
echo "  Eureka           http://localhost:8761"
echo "  RabbitMQ console http://localhost:15672  (petcare / petcare123)"
echo "Press Ctrl+C to stop."
wait
