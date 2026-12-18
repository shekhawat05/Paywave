#!/usr/bin/env bash
# Walks through the whole business flow via the API gateway with curl.
# Run after ./run-all.sh. Only needs bash, curl and grep.
set -uo pipefail
GW=${GATEWAY_URL:-http://localhost:8080}
USER_NAME="karan$RANDOM"

step() { echo; echo "=== $1"; }
field() { grep -o "\"$1\":\"[^\"]*\"" | head -1 | cut -d'"' -f4; }

step "1. No token -> the gateway answers 401 itself"
curl -s "$GW/api/payments"; echo

step "2. Register $USER_NAME (auth-service saves the user, publishes user.registered)"
curl -s -X POST "$GW/api/auth/register" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$USER_NAME\",\"email\":\"$USER_NAME@example.com\",\"password\":\"Secret@123\",\"fullName\":\"Karan Demo\"}"; echo

step "3. Validation error example (bad email, short password)"
curl -s -X POST "$GW/api/auth/register" -H 'Content-Type: application/json' \
  -d '{"username":"x","email":"not-an-email","password":"123","fullName":""}'; echo

step "4. Login -> JWT"
LOGIN=$(curl -s -X POST "$GW/api/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$USER_NAME\",\"password\":\"Secret@123\"}")
echo "$LOGIN"
TOKEN=$(echo "$LOGIN" | field accessToken)
AUTH="Authorization: Bearer $TOKEN"

sleep 2
step "5. Wallet (opened by wallet-service when it consumed user.registered)"
curl -s "$GW/api/wallets/me" -H "$AUTH"; echo

step "6. Pay an electricity bill of 450 -> 202 Accepted, status PENDING"
PAY=$(curl -s -X POST "$GW/api/payments" -H "$AUTH" -H 'Content-Type: application/json' \
  -H "Idempotency-Key: bill-$USER_NAME-1" \
  -d '{"billerName":"MSEB Electricity","billType":"ELECTRICITY","consumerNumber":"CN-100200300","amount":450.00}')
echo "$PAY"
PAY_ID=$(echo "$PAY" | field id)

step "7. Same request again with the same Idempotency-Key -> same payment id, no double charge"
curl -s -X POST "$GW/api/payments" -H "$AUTH" -H 'Content-Type: application/json' \
  -H "Idempotency-Key: bill-$USER_NAME-1" \
  -d '{"billerName":"MSEB Electricity","billType":"ELECTRICITY","consumerNumber":"CN-100200300","amount":450.00}'; echo

sleep 3
step "8. Payment status after the wallet's verdict came back over Kafka"
curl -s "$GW/api/payments/$PAY_ID" -H "$AUTH"; echo

step "9. Pay 900 with only 550 left -> FAILED (Insufficient balance)"
PAY2=$(curl -s -X POST "$GW/api/payments" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"billerName":"Airtel Postpaid","billType":"MOBILE_RECHARGE","consumerNumber":"9876543210","amount":900.00}')
PAY2_ID=$(echo "$PAY2" | field id)
sleep 3
curl -s "$GW/api/payments/$PAY2_ID" -H "$AUTH"; echo

step "10. Wallet ledger"
curl -s "$GW/api/wallets/me/transactions" -H "$AUTH"; echo

step "11. Notifications (welcome + success + failure)"
curl -s "$GW/api/notifications" -H "$AUTH"; echo

step "12. Forged identity header is ignored: the gateway replaces X-User-Id with the one from the token"
curl -s "$GW/api/wallets/me" -H "$AUTH" -H "X-User-Id: 999"; echo

echo
echo "Optional DLT demo: pay biller \"FAIL_NOTIFICATION\" and watch logs/notification-service.log"
echo "for 2 retries and then 'DEAD LETTER on payment.completed.DLT'."
