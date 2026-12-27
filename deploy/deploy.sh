#!/bin/bash
set -euo pipefail

read -r action sha extra <<< "${SSH_ORIGINAL_COMMAND:-}"
if [[ "$action" != "deploy" || -n "${extra:-}" || ! "${sha:-}" =~ ^[0-9a-f]{40}$ ]]; then
  echo "Refused. Usage: deploy <commit-sha>" >&2
  exit 1
fi

cd /opt/orderly
# Aliases don't exist in scripts, so use a function
dc() { docker compose -f compose.prod.yaml --env-file prod.env "$@"; }

export IMAGE_TAG="$sha"
dc pull
dc up -d --wait --wait-timeout 300
echo "$sha" > DEPLOYED_SHA
# Remove images no container uses (old versions); an old version can be pulled again from ghcr
docker image prune -af
echo "Deployed $sha"