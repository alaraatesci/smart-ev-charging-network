#!/usr/bin/env bash
# Deploys the Smart EV Charging Network to Azure Container Apps with main.bicep (docs/DEPLOYMENT_AZURE.md).
#
#   deploy/azure/deploy.sh             create or update everything (run again after a new image)
#   deploy/azure/deploy.sh --what-if   show what Azure would change, change nothing
#   deploy/azure/deploy.sh --check     only validate deploy/azure/azure.env, no Azure calls
#
# Settings come from deploy/azure/azure.env (copy azure.env.example). Secrets are passed to Azure in a
# temporary parameters file (mode 600, deleted on exit), never on the command line, and are never printed.
# Needs: bash, jq and, except for --check, the Azure CLI signed in (az login).
set -euo pipefail

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ENV_FILE="${AZURE_ENV_FILE:-$DIR/azure.env}"
MODE="${1:-deploy}"
case "$MODE" in
  deploy | --what-if | --check) ;;
  *) echo "Usage: $0 [--what-if | --check]" >&2; exit 2 ;;
esac

die() { echo "ERROR: $*" >&2; exit 1; }

[[ -f "$ENV_FILE" ]] || die "$ENV_FILE not found. Copy deploy/azure/azure.env.example to it and fill it in."
set -a
# shellcheck source=/dev/null
source "$ENV_FILE"
set +a

required=(AZURE_RESOURCE_GROUP AZURE_LOCATION AZURE_ENVIRONMENT IMAGE_REGISTRY IMAGE_TAG JWT_SECRET RABBITMQ_URL)
for svc in STATION RESERVATION CHARGING BILLING; do
  required+=("${svc}_DB_URL" "${svc}_DB_USER" "${svc}_DB_PASSWORD")
done
missing=()
for name in "${required[@]}"; do
  [[ -n "${!name:-}" ]] || missing+=("$name")
done
((${#missing[@]} == 0)) || die "empty in $ENV_FILE: ${missing[*]}"

((${#JWT_SECRET} >= 32)) || die "JWT_SECRET must be at least 32 characters (openssl rand -base64 48)."
for svc in STATION RESERVATION CHARGING BILLING; do
  url_var="${svc}_DB_URL"
  url="${!url_var}"
  [[ "$url" == jdbc:postgresql://* ]] || die "$url_var must start with jdbc:postgresql:// (not postgresql://)."
  [[ "$url" == *sslmode=require* ]] || die "$url_var must end with ?sslmode=require (Neon accepts only TLS)."
  [[ "$url" != *-pooler.* ]] || die "$url_var uses Neon's pooled host (-pooler); use the direct host (Flyway needs it)."
done
[[ "$RABBITMQ_URL" =~ ^amqps://[^:/@]+:([^@]+)@[^/]+/.+$ ]] \
  || die "RABBITMQ_URL must look like amqps://user:password@host/vhost (CloudAMQP's AMQPS URL)."
RABBITMQ_PASSWORD="${BASH_REMATCH[1]}"
if [[ -n "${GHCR_USERNAME:-}" && -z "${GHCR_TOKEN:-}" ]] || [[ -z "${GHCR_USERNAME:-}" && -n "${GHCR_TOKEN:-}" ]]; then
  die "set both GHCR_USERNAME and GHCR_TOKEN (private packages) or neither (public packages)."
fi
echo "Settings in $ENV_FILE look complete."
[[ "$MODE" == "--check" ]] && exit 0

command -v az >/dev/null || die "Azure CLI (az) not found: https://learn.microsoft.com/cli/azure/install-azure-cli"
command -v jq >/dev/null || die "jq not found."
az account show -o none 2>/dev/null || die "not signed in to Azure: run az login"

PARAMS_FILE="$(mktemp)"
chmod 600 "$PARAMS_FILE"
trap 'rm -f "$PARAMS_FILE"' EXIT
jq -n \
  --arg location "$AZURE_LOCATION" --arg environmentName "$AZURE_ENVIRONMENT" \
  --arg imageRegistry "$IMAGE_REGISTRY" --arg imageTag "$IMAGE_TAG" \
  --arg ghcrUsername "${GHCR_USERNAME:-}" --arg ghcrToken "${GHCR_TOKEN:-}" \
  --arg jwtSecret "$JWT_SECRET" \
  --arg stationDbUrl "$STATION_DB_URL" --arg stationDbUser "$STATION_DB_USER" --arg stationDbPassword "$STATION_DB_PASSWORD" \
  --arg reservationDbUrl "$RESERVATION_DB_URL" --arg reservationDbUser "$RESERVATION_DB_USER" --arg reservationDbPassword "$RESERVATION_DB_PASSWORD" \
  --arg chargingDbUrl "$CHARGING_DB_URL" --arg chargingDbUser "$CHARGING_DB_USER" --arg chargingDbPassword "$CHARGING_DB_PASSWORD" \
  --arg billingDbUrl "$BILLING_DB_URL" --arg billingDbUser "$BILLING_DB_USER" --arg billingDbPassword "$BILLING_DB_PASSWORD" \
  --arg rabbitmqUrl "$RABBITMQ_URL" --arg rabbitmqPassword "$RABBITMQ_PASSWORD" \
  --arg chargingSimulationPowerKw "${CHARGING_SIMULATION_POWER_KW:-22}" \
  '{ "$schema": "https://schema.management.azure.com/schemas/2019-04-01/deploymentParameters.json#",
     contentVersion: "1.0.0.0",
     parameters: ($ARGS.named | with_entries(.value = {value: .value})) }' > "$PARAMS_FILE"

echo "Registering the Microsoft.App provider (only slow the first time)..."
az provider register --namespace Microsoft.App --wait -o none

echo "Resource group $AZURE_RESOURCE_GROUP in $AZURE_LOCATION..."
az group create --name "$AZURE_RESOURCE_GROUP" --location "$AZURE_LOCATION" -o none

if [[ "$MODE" == "--what-if" ]]; then
  az deployment group what-if --resource-group "$AZURE_RESOURCE_GROUP" \
    --template-file "$DIR/main.bicep" --parameters "@$PARAMS_FILE"
  exit 0
fi

echo "Deploying (the first run takes about 5-10 minutes)..."
url="$(az deployment group create --resource-group "$AZURE_RESOURCE_GROUP" --name ev-charging \
  --template-file "$DIR/main.bicep" --parameters "@$PARAMS_FILE" \
  --query properties.outputs.frontendUrl.value -o tsv)"
echo
echo "Deployed. Frontend: $url"
echo "The apps start from zero on the first request (about 30-60 s). Wake them all with:"
echo "  scripts/warm-up.sh $url"
