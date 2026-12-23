#!/usr/bin/env bash
# Deletes the whole Azure deployment: the resource group with the Container Apps environment and all apps.
# Neon, CloudAMQP and the GHCR images are not touched (delete them in their own dashboards if needed).
#   deploy/azure/teardown.sh
set -euo pipefail

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ENV_FILE="${AZURE_ENV_FILE:-$DIR/azure.env}"
[[ -f "$ENV_FILE" ]] || { echo "ERROR: $ENV_FILE not found." >&2; exit 1; }
set -a
# shellcheck source=/dev/null
source "$ENV_FILE"
set +a
: "${AZURE_RESOURCE_GROUP:?AZURE_RESOURCE_GROUP is empty in $ENV_FILE}"

az group show --name "$AZURE_RESOURCE_GROUP" -o none 2>/dev/null \
  || { echo "Resource group $AZURE_RESOURCE_GROUP does not exist; nothing to delete."; exit 0; }
echo "This permanently deletes resource group '$AZURE_RESOURCE_GROUP' and everything in it."
read -r -p "Type the resource group name to confirm: " answer
[[ "$answer" == "$AZURE_RESOURCE_GROUP" ]] || { echo "Not confirmed; nothing deleted."; exit 1; }
az group delete --name "$AZURE_RESOURCE_GROUP" --yes
echo "Deleted $AZURE_RESOURCE_GROUP."
