#!/usr/bin/env bash
# Builds everything and starts all six services in the background, in the right order.
# Logs go to ./logs/<service>.log. Stop everything with ./stop-all.sh
# Needs: Java 17+, Maven, and Kafka on localhost:9092 (docker compose up -d).
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p logs

echo "Building..."
mvn -q -DskipTests package

wait_for() { # url, name
  printf "Waiting for %s" "$2"
  for _ in $(seq 1 90); do
    if curl -sf "$1" >/dev/null 2>&1; then echo " - up"; return 0; fi
    printf "."; sleep 2
  done
  echo " - did not start, see logs/$2.log"; exit 1
}

start() { # module, port
  nohup java -jar "$1/target/$1-1.0.0.jar" > "logs/$1.log" 2>&1 &
  echo $! > "logs/$1.pid"
  echo "Started $1 (pid $!) on port $2"
}

start discovery-server 8761
wait_for http://localhost:8761 discovery-server

for svc in "auth-service 8081" "payment-service 8082" "wallet-service 8083" "notification-service 8084"; do
  set -- $svc; start "$1" "$2"
done
for svc in "auth-service 8081" "payment-service 8082" "wallet-service 8083" "notification-service 8084"; do
  set -- $svc; wait_for "http://localhost:$2/actuator/health" "$1"
done

start api-gateway 8080
wait_for http://localhost:8080/actuator/health api-gateway

echo
echo "All up. Eureka dashboard: http://localhost:8761  Gateway: http://localhost:8080"
echo "Give Eureka ~30 seconds to share the registry with the gateway, then run ./demo.sh"
