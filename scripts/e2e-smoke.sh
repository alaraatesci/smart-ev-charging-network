#!/usr/bin/env bash
# End-to-end smoke test of the whole Smart EV Charging Network, through the frontend's nginx routing.
# shellcheck disable=SC2015  # pass() never fails, so "A && pass || fail" is safe here.
#
#   ./scripts/e2e-smoke.sh [base-url]      default: http://localhost:5173
#
# Flow: browse stations (Station) -> register + login (Reservation, JWT) -> check availability ->
# reserve a charging point (price snapshot) -> start + stop charging (Charging, forwards the JWT to
# Reservation) -> invoice created (Billing) and reservation completed (Reservation) from the RabbitMQ event.
# Also checks 401/403 and conflicts.
# Needs: bash, curl, jq. Creates two new users with random e-mail addresses on every run.
set -euo pipefail

BASE="${1:-http://localhost:5173}"
RUN_ID="$(date +%s)-$RANDOM"
PASSWORD="smoke-test-$RANDOM$RANDOM"
failures=0
BODY_FILE="$(mktemp)"
trap 'rm -f "$BODY_FILE"' EXIT

pass() { echo "PASS  $1"; }
fail() { echo "FAIL  $1"; failures=$((failures + 1)); }
check() { if [[ "$2" == "$3" ]]; then pass "$1"; else fail "$1 (expected $3, got $2)"; fi; }

# request METHOD PATH [TOKEN] [JSON] -> sets STATUS and BODY
request() {
  local method="$1" path="$2" token="${3:-}" body="${4:-}"
  local args=(-sS -o "$BODY_FILE" -w '%{http_code}' -X "$method" -H 'Accept: application/json')
  [[ -n "$token" ]] && args+=(-H "Authorization: Bearer $token")
  [[ -n "$body" ]] && args+=(-H 'Content-Type: application/json' --data "$body")
  STATUS="$(curl "${args[@]}" "$BASE$path")"
  BODY="$(cat "$BODY_FILE")"
}

iso() { date -u -d "@$1" +%Y-%m-%dT%H:%M:%SZ 2>/dev/null || date -u -r "$1" +%Y-%m-%dT%H:%M:%SZ; }

# register_and_login NAME -> sets TOKEN (not a subshell, so failures are counted)
register_and_login() {
  local email="smoke-$1-$RUN_ID@example.com"
  request POST /api/auth/register "" "{\"email\":\"$email\",\"password\":\"$PASSWORD\"}"
  check "register $1" "$STATUS" 200
  request POST /api/auth/login "" "{\"email\":\"$email\",\"password\":\"$PASSWORD\"}"
  check "login $1" "$STATUS" 200
  TOKEN="$(jq -r .accessToken <<< "$BODY")"
}

echo "== Smart EV Charging Network smoke test against $BASE"

# --- Station Service (public) ---
request GET /api/stations
check "GET /api/stations" "$STATUS" 200
POINTS="$(jq -r '[.[] | .chargingPoints[] | select(.status == "AVAILABLE") | .id] | join(" ")' <<< "$BODY")"
[[ -n "$POINTS" ]] && pass "stations list has AVAILABLE charging points" || fail "no AVAILABLE charging points"

# --- Reservation Service: auth ---
register_and_login driver-a; TOKEN_A="$TOKEN"
register_and_login driver-b; TOKEN_B="$TOKEN"
request GET /api/reservations/user
check "reservations without a token -> 401" "$STATUS" 401
request GET /api/charging/sessions
check "charging without a token -> 401" "$STATUS" 401
request GET /api/billing/bills "not-a-jwt"
check "billing with an invalid token -> 401" "$STATUS" 401

# --- Availability + reservation that is current now (so charging may start) ---
NOW="$(date -u +%s)"
START="$(iso $((NOW - 60)))"
END="$(iso $((NOW + 3600)))"
POINT=""
for candidate in $POINTS; do
  request GET "/api/charging-points/$candidate/availability?start=$START&end=$END"
  if [[ "$STATUS" == 200 && "$(jq -r .available <<< "$BODY")" == true ]]; then POINT="$candidate"; break; fi
done
[[ -n "$POINT" ]] && pass "found a free charging point ($POINT) via the availability endpoint" \
  || { fail "no free charging point for $START..$END"; exit 1; }

request GET "/api/charging-points/$POINT"
# Prices are compared as numbers (Station sends 7.50, Billing stores 7.5000).
num() { jq -r "$1 | tonumber * 10000 | round"; }
PRICE="$(num .pricePerKwh <<< "$BODY")"

request POST /api/reservations "$TOKEN_A" "{\"chargingPointId\":$POINT,\"startTime\":\"$START\",\"endTime\":\"$END\"}"
check "create reservation" "$STATUS" 200
RESERVATION_ID="$(jq -r .id <<< "$BODY")"
check "reservation snapshots the Station price" "$(num .pricePerKwh <<< "$BODY")" "$PRICE"

request GET "/api/charging-points/$POINT/availability?start=$START&end=$END"
check "availability is false after booking" "$(jq -r .available <<< "$BODY")" false
request POST /api/reservations "$TOKEN_B" "{\"chargingPointId\":$POINT,\"startTime\":\"$START\",\"endTime\":\"$END\"}"
check "overlapping reservation -> 409" "$STATUS" 409
request GET "/api/reservations/$RESERVATION_ID" "$TOKEN_B"
check "another user's reservation -> 403" "$STATUS" 403

# --- Charging Service (validates the reservation with the forwarded JWT) ---
request POST /api/charging/sessions "$TOKEN_B" "{\"reservationId\":$RESERVATION_ID}"
[[ "$STATUS" == 403 || "$STATUS" == 404 ]] && pass "another user cannot start charging ($STATUS)" \
  || fail "another user starting charging returned $STATUS"
request POST /api/charging/sessions "$TOKEN_A" "{\"reservationId\":$RESERVATION_ID}"
check "start charging" "$STATUS" 201
SESSION_ID="$(jq -r .id <<< "$BODY")"
request PUT "/api/reservations/$RESERVATION_ID/cancel" "$TOKEN_A"
check "cancel while charging -> 409" "$STATUS" 409
sleep 3
request POST "/api/charging/sessions/$SESSION_ID/stop" "$TOKEN_A"
check "stop charging" "$STATUS" 200
check "session is COMPLETED" "$(jq -r .status <<< "$BODY")" COMPLETED
ENERGY="$(jq -r .energyKwh <<< "$BODY")"
echo "      energy: $ENERGY kWh"

# --- Billing Service (bill created from the ChargingSessionCompleted event via RabbitMQ) ---
BILL=""
for _ in $(seq 1 20); do
  request GET "/api/billing/bills?sessionId=$SESSION_ID" "$TOKEN_A"
  if [[ "$STATUS" == 200 && "$(jq 'length' <<< "$BODY")" -gt 0 ]]; then BILL="$(jq -c '.[0]' <<< "$BODY")"; break; fi
  sleep 1
done
if [[ -n "$BILL" ]]; then
  pass "bill created asynchronously: $(jq -r '"#\(.id) \(.amount) \(.currency) \(.paymentStatus)"' <<< "$BILL")"
  check "bill uses the reserved price" "$(num .pricePerKwh <<< "$BILL")" "$PRICE"
else
  fail "no bill for session $SESSION_ID after 20 s"
fi
request GET /api/billing/bills "$TOKEN_B"
check "another user sees no bills" "$(jq 'length' <<< "$BODY")" 0

# --- Reservation completed by the same event (its own RabbitMQ queue) ---
RESERVATION_STATUS=""
for _ in $(seq 1 20); do
  request GET "/api/reservations/$RESERVATION_ID" "$TOKEN_A"
  RESERVATION_STATUS="$(jq -r .status <<< "$BODY")"
  if [[ "$RESERVATION_STATUS" == COMPLETED ]]; then break; fi
  sleep 1
done
check "reservation is COMPLETED after charging" "$RESERVATION_STATUS" COMPLETED
request GET "/api/charging-points/$POINT/availability?start=$START&end=$END"
check "charging point is available again" "$(jq -r .available <<< "$BODY")" true
request PUT "/api/reservations/$RESERVATION_ID/cancel" "$TOKEN_A"
check "cancel a completed reservation -> 409" "$STATUS" 409

# --- Cancel a future reservation ---
FUTURE_START="$(iso $((NOW + 86400 * 30)))"
FUTURE_END="$(iso $((NOW + 86400 * 30 + 3600)))"
request POST /api/reservations "$TOKEN_A" "{\"chargingPointId\":$POINT,\"startTime\":\"$FUTURE_START\",\"endTime\":\"$FUTURE_END\"}"
FUTURE_ID="$(jq -r .id <<< "$BODY")"
request PUT "/api/reservations/$FUTURE_ID/cancel" "$TOKEN_A"
check "cancel reservation" "$(jq -r .status <<< "$BODY")" CANCELLED

echo
if (( failures > 0 )); then
  echo "$failures check(s) FAILED"
  exit 1
fi
echo "All end-to-end checks passed."
