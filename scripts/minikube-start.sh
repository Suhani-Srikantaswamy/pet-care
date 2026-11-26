#!/usr/bin/env bash
# Starts a minikube cluster big enough for 6 Spring Boot services + 4 PostgreSQL + RabbitMQ
set -euo pipefail
minikube start --driver=docker --container-runtime=docker --cpus=4 --memory=6144 --disk-size=20g
minikube addons enable metrics-server || true
kubectl get nodes
