#!/usr/bin/env bash
# One-time setup of the local SonarQube container for the greet-service pipeline.
#   1. changes the default admin password
#   2. creates project greet-service and a "No Bugs" quality gate (fails if the code has ANY bug)
#   3. creates a token for Jenkins and prints it
#
# Usage:  SONAR_PW='your-new-admin-password' ./sonar-setup.sh
set -euo pipefail

SONAR=${SONAR_URL:-http://localhost:9000}
: "${SONAR_PW:?set SONAR_PW to the new admin password}"

# 1. change default password (ignored if already changed)
curl -s -o /dev/null -u admin:admin -X POST "$SONAR/api/users/change_password" \
  --data-urlencode login=admin --data-urlencode previousPassword=admin \
  --data-urlencode "password=$SONAR_PW" || true
AUTH="admin:$SONAR_PW"

# 2. quality gate "No Bugs"
curl -sf -u "$AUTH" -X POST "$SONAR/api/qualitygates/create" --data-urlencode "name=No Bugs" >/dev/null || true

# Newer SonarQube (MQR mode) calls bugs "reliability issues"; older versions use "bugs".
METRIC=$(curl -sf -u "$AUTH" "$SONAR/api/metrics/search?ps=500" | python3 -c '
import json,sys
keys={m["key"] for m in json.load(sys.stdin)["metrics"]}
print("software_quality_reliability_issues" if "software_quality_reliability_issues" in keys else "bugs")')
echo "Bug metric: $METRIC"

curl -sf -u "$AUTH" -X POST "$SONAR/api/qualitygates/create_condition" \
  --data-urlencode "gateName=No Bugs" --data-urlencode "metric=$METRIC" \
  --data-urlencode op=GT --data-urlencode error=0 >/dev/null || echo "(condition may already exist)"
# SonarQube adds "Clean as You Code" conditions (new-code coverage >= 80%, etc.) to every
# new gate. Remove them so the gate fails ONLY on bugs.
curl -sf -u "$AUTH" "$SONAR/api/qualitygates/show?name=No%20Bugs" | python3 -c '
import json,sys
for c in json.load(sys.stdin)["conditions"]:
    if c["metric"] not in ("bugs","software_quality_reliability_issues"): print(c["id"])' |
while read -r id; do
  curl -sf -u "$AUTH" -X POST "$SONAR/api/qualitygates/delete_condition" -d "id=$id" >/dev/null
done

# project + gate assignment
curl -s -o /dev/null -u "$AUTH" -X POST "$SONAR/api/projects/create" \
  -d project=greet-service -d name=greet-service -d mainBranch=main || true
curl -sf -u "$AUTH" -X POST "$SONAR/api/qualitygates/select" \
  --data-urlencode "gateName=No Bugs" -d projectKey=greet-service >/dev/null
echo "Project greet-service uses quality gate 'No Bugs': fails when $METRIC > 0"

# 3. token for Jenkins
curl -sf -u "$AUTH" -X POST "$SONAR/api/user_tokens/revoke" --data-urlencode name=jenkins >/dev/null || true
TOKEN=$(curl -sf -u "$AUTH" -X POST "$SONAR/api/user_tokens/generate" \
  --data-urlencode name=jenkins --data-urlencode type=PROJECT_ANALYSIS_TOKEN \
  --data-urlencode projectKey=greet-service |
  python3 -c 'import json,sys;print(json.load(sys.stdin)["token"])')
echo
echo "Jenkins token: $TOKEN"
echo "Add it in Jenkins: Manage Jenkins > Credentials > (global) > Add > Kind 'Secret text', ID 'sonar-token'"
