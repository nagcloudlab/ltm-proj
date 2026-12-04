#!/usr/bin/env bash
# Load generator for transfer-service: triggers transfers so the Grafana
# dashboards (and logs) have something to show.
#
# Usage: ./load.sh [options]
#   -u URL        base URL                         (default http://localhost:8080)
#   -c USERS      parallel users                   (default 2)
#   -r RATE       transfers per second, per user   (default 3)
#   -d SECONDS    how long to run; 0 = until Ctrl+C (default 0)
#   -e PERCENT    share of requests that fail on purpose (default 10)
#   -s SCENARIO   normal | errors | spike | slow-burn  (default normal)
#   -h            help
#
# Scenarios (what to look for in Grafana):
#   normal     steady traffic, a few failures (404 / 422 / 400)
#   errors     50% failures: watch "Failure ratio" and "Failures by reason"
#   spike      10 s quiet, 20 s at 10x the rate, repeat: watch latency and pool
#   slow-burn  rate grows by one step every 15 s: watch transfers/sec climb
#
# Examples:
#   ./load.sh                          # ~6 transfers/sec until Ctrl+C
#   ./load.sh -c 5 -r 4 -d 120         # 5 users x 4/s for 2 minutes
#   ./load.sh -s errors -d 60
#   ./load.sh -s spike -c 4
#
# Successful transfers go back and forth between 123 and 456, so balances
# stay roughly stable. With several users hitting the same two accounts you
# will also see some 409 CONCURRENT_UPDATE: that is optimistic locking working.

set -u

URL=http://localhost:8080
USERS=2
RATE=3
DURATION=0
ERROR_PCT=10
SCENARIO=normal

usage() { sed -n '2,30p' "$0" | sed 's/^# \{0,1\}//'; exit "${1:-0}"; }

while getopts "u:c:r:d:e:s:h" opt; do
  case $opt in
    u) URL=$OPTARG ;;
    c) USERS=$OPTARG ;;
    r) RATE=$OPTARG ;;
    d) DURATION=$OPTARG ;;
    e) ERROR_PCT=$OPTARG ;;
    s) SCENARIO=$OPTARG ;;
    h) usage 0 ;;
    *) usage 1 ;;
  esac
done

case $SCENARIO in
  normal|spike|slow-burn) ;;
  errors) ERROR_PCT=50 ;;
  *) echo "Unknown scenario: $SCENARIO"; usage 1 ;;
esac

if ! curl -s -o /dev/null --max-time 3 "$URL/livez"; then
  echo "transfer-service is not reachable at $URL (is it running?)"; exit 1
fi

RESULTS=$(mktemp -t transfer-load.XXXXXX)
START=$(date +%s)

# ---- one request -------------------------------------------------------------
send() {
  local body=$1
  curl -s -o /dev/null -w '%{http_code}\n' --max-time 10 \
       -X POST "$URL/api/v1/transfers" \
       -H 'Content-Type: application/json' -d "$body" >> "$RESULTS"
}

pick_request() {
  if (( RANDOM % 100 < ERROR_PCT )); then
    case $((RANDOM % 4)) in
      0) echo '{"fromAccount":"999","toAccount":"456","amount":10}' ;;        # 404 ACCOUNT_NOT_FOUND
      1) echo '{"fromAccount":"123","toAccount":"456","amount":999999}' ;;    # 422 INSUFFICIENT_BALANCE
      2) echo '{"fromAccount":"123","toAccount":"456","amount":"abc"}' ;;     # 400 MALFORMED_REQUEST
      3) echo '{"fromAccount":"123","toAccount":"123","amount":5}' ;;         # 400 INVALID_TRANSFER
    esac
  else
    local amount=$(( (RANDOM % 20) + 1 ))
    if (( RANDOM % 2 )); then
      echo "{\"fromAccount\":\"123\",\"toAccount\":\"456\",\"amount\":$amount}"
    else
      echo "{\"fromAccount\":\"456\",\"toAccount\":\"123\",\"amount\":$amount}"
    fi
  fi
}

# Current per-user rate, by scenario and elapsed time.
current_rate() {
  local elapsed=$(( $(date +%s) - START ))
  case $SCENARIO in
    spike)     if (( elapsed % 30 >= 10 )); then echo $((RATE * 10)); else echo "$RATE"; fi ;;
    slow-burn) echo $(( RATE + elapsed / 15 )) ;;
    *)         echo "$RATE" ;;
  esac
}

# ---- one simulated user ------------------------------------------------------
user() {
  trap 'exit 0' TERM          # stop quietly when the script ends
  while true; do
    send "$(pick_request)"
    sleep "$(awk "BEGIN { print 1 / $(current_rate) }")"
  done
}

# ---- reporting ---------------------------------------------------------------
summary() {
  sort "$RESULTS" | uniq -c | sort -k2 | awk '
    BEGIN { names["201"]="created"; names["400"]="bad request"; names["404"]="not found";
            names["409"]="concurrent update"; names["422"]="insufficient balance";
            names["500"]="SERVER ERROR"; names["503"]="DB unavailable"; names["000"]="no response" }
    { total += $1; line[NR] = sprintf("  %s  %-20s %6d", $2, names[$2], $1) }
    END { for (i = 1; i <= NR; i++) print line[i]; printf "  total                     %6d\n", total }'
}

stop() {
  trap - INT TERM
  kill $(jobs -p) 2>/dev/null
  wait 2>/dev/null
  local elapsed=$(( $(date +%s) - START ))
  (( elapsed == 0 )) && elapsed=1
  local total; total=$(wc -l < "$RESULTS" | tr -d ' ')
  echo
  echo "Finished: $total requests in ${elapsed}s (~$(( total / elapsed ))/s)"
  summary
  rm -f "$RESULTS"
  exit 0
}
trap stop INT TERM

echo "Load: scenario=$SCENARIO users=$USERS rate=${RATE}/s per user errors=${ERROR_PCT}% url=$URL"
[[ $DURATION -gt 0 ]] && echo "Running for ${DURATION}s" || echo "Running until Ctrl+C"

for _ in $(seq "$USERS"); do user & done

while true; do
  sleep 1
  elapsed=$(( $(date +%s) - START ))
  if (( DURATION > 0 && elapsed >= DURATION )); then stop; fi
  (( elapsed % 5 == 0 )) || continue
  total=$(wc -l < "$RESULTS" | tr -d ' ')
  ok=$(grep -c '^201' "$RESULTS")
  printf '[%4ss] sent %6d   ok %6d   failed %6d   (rate now %s/s per user)\n' \
         "$elapsed" "$total" "$ok" $((total - ok)) "$(current_rate)"
done
