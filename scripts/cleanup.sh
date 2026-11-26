#!/usr/bin/env bash
# Removes the whole petcare deployment from minikube.
#
#   ./scripts/cleanup.sh              -> deletes the namespace; database files are KEPT on the minikube
#                                        node, so the next deploy.sh starts with the same data (persistence)
#   ./scripts/cleanup.sh --wipe-data  -> also erases the PostgreSQL data, so the next deploy starts fresh
#                                        (seeded caretakers, admin user, no bookings)
set -uo pipefail

kubectl delete namespace petcare --ignore-not-found --wait=true

if [[ "${1:-}" == "--wipe-data" ]]; then
  # minikube's hostpath provisioner stores volumes under /tmp/hostpath-provisioner/<namespace>/<pvc>
  # and does not remove the folder when the volume is released, so erase it explicitly.
  kubectl get pv -o jsonpath='{range .items[?(@.spec.claimRef.namespace=="petcare")]}{.metadata.name}{"\n"}{end}' \
    | xargs -r kubectl delete pv --ignore-not-found
  minikube ssh -- sudo rm -rf /tmp/hostpath-provisioner/petcare
  echo "Database volumes wiped - the next ./scripts/deploy.sh starts with fresh seed data."
else
  echo "Namespace removed. Database files were kept (use --wipe-data to erase them)."
fi
