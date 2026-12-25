#!/usr/bin/env bash
# Dev helper: simulate pricing/payment/matching/driver events for a trip.
# Usage:  
#  export TRIP=<tripId> 
#   source scripts/saga-sim.sh


DIR=trip-service/src/test/resources/avro/inbound
AUTH=44444444-4444-4444-4444-444444444444
DRIVER=33333333-3333-3333-3333-333333333333

if [ -z "$TRIP" ]; then
  echo "Set TRIP first, e.g. TRIP=<tripId> source scripts/saga-sim.sh"
  return 1 2>/dev/null || exit 1
fi

# send <topic> <schema-file> '<extra json fields>'
send() {
  local topic=$1 file=$2 extra=$3
  local eid=${EVENT_ID:-$(cat /proc/sys/kernel/random/uuid)}
  local body="{\"eventId\":\"$eid\",\"occurredAt\":$(date +%s%3N),\"tripId\":\"$TRIP\"${extra:+,$extra}}"
  echo "$body" | docker exec -i trip-schema-registry kafka-avro-console-producer \
    --bootstrap-server kafka:29092 --topic "$topic" \
    --property schema.registry.url=http://schema-registry:8081 \
    --property value.schema="$(jq -c . "$file")" \
    --property value.subject.name.strategy=io.confluent.kafka.serializers.subject.TopicRecordNameStrategy 2>&1 \
    | grep -E "Exception|ERROR"
  return 0
}

status() {
  curl -s "localhost:8080/api/v1/trips/$TRIP" | jq -c '{tripStatus,driverId,estimatedFare,finalFare}'
}

cmds() {
  for t in payment-commands match-commands; do
    echo "== $t"
    docker exec trip-schema-registry kafka-avro-console-consumer --bootstrap-server kafka:29092 \
      --topic "$t" --from-beginning --timeout-ms 6000 \
      --property schema.registry.url=http://schema-registry:8081 2>/dev/null
  done
}

echo "Loaded. TRIP=$TRIP  (functions: send, status, cmds)"