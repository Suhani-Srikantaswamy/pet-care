#!/usr/bin/env bash
# Deploys the whole platform to minikube and waits until everything is ready.
set -euo pipefail
cd "$(dirname "$0")/.."
NS=petcare

kubectl apply -f k8s/00-namespace.yaml
kubectl apply -f k8s/01-config-and-secrets.yaml
kubectl apply -f k8s/02-databases.yaml -f k8s/03-rabbitmq.yaml
kubectl apply -f k8s/04-discovery-service.yaml
kubectl apply -f k8s/05-user-service.yaml -f k8s/06-caretaker-service.yaml \
              -f k8s/07-booking-service.yaml -f k8s/08-notification-service.yaml
kubectl apply -f k8s/09-api-gateway.yaml

echo ">> Waiting for all deployments (first start can take a few minutes)..."
for d in user-db caretaker-db booking-db notification-db rabbitmq discovery-service \
         user-service caretaker-service booking-service notification-service api-gateway; do
  kubectl rollout status deployment/$d -n $NS --timeout=420s
done

echo ">> Waiting until all 5 services are registered (UP) in Eureka..."
for i in $(seq 1 60); do
  kubectl get --raw "/api/v1/namespaces/$NS/services/discovery-service:8761/proxy/eureka/apps" 2>/dev/null \
    | grep -q '"apps__hashcode":"UP_5_"' && break
  sleep 3
done
sleep 15   # give the gateway time to fetch the registry

kubectl get pods,svc -n $NS
cat <<MSG

All services are up. To reach the gateway from your Mac run (keep it open):
    kubectl port-forward -n $NS svc/api-gateway 8080:8080
Then open http://localhost:8080 (web UI) or run ./scripts/demo-flow.sh

Eureka dashboard : kubectl port-forward -n $NS svc/discovery-service 8761:8761  -> http://localhost:8761
RabbitMQ console : kubectl port-forward -n $NS svc/rabbitmq 15672:15672          -> http://localhost:15672 (petcare/petcare123)
MSG
