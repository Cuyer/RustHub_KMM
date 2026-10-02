#!/usr/bin/env bash
# Runs the production restore client against a loopback TheDome server and disposable Mongo.
set -euo pipefail
umask 077

rusthub_dir=$(cd "$(dirname "$0")/.." && pwd)
: "${THEDOME_DIR:?Set THEDOME_DIR to the local TheDome checkout}"
run_dir=$(mktemp -d "${TMPDIR:-/tmp}/rusthub-restore-e2e.XXXXXX")
server_pid=
mongo_pid=
export RESTORE_E2E_STATE_FILE="$run_dir/state.json"

cleanup() {
    if [[ -f "$RESTORE_E2E_STATE_FILE" ]]; then
        python3 - "$RESTORE_E2E_STATE_FILE" <<'PY' || true
import json,sys,urllib.request
state=json.load(open(sys.argv[1]))
request=urllib.request.Request(state['baseUrl']+'__e2e/shutdown',data=b'',headers={
    'X-Origin-Secret':state['originSecret'],'X-Firebase-AppCheck':state['appCheckToken']})
try: urllib.request.urlopen(request,timeout=5).close()
except Exception: pass
PY
    fi
    if [[ -n "$server_pid" ]]; then
        for _ in {1..10}; do
            kill -0 "$server_pid" 2>/dev/null || break
            sleep 1
        done
        kill "$server_pid" 2>/dev/null || true
        wait "$server_pid" 2>/dev/null || true
    fi
    if [[ -n "$mongo_pid" ]]; then
        kill "$mongo_pid" 2>/dev/null || true
        wait "$mongo_pid" 2>/dev/null || true
    fi
    # State contains ephemeral test credentials. Keep diagnostic logs, remove credentials.
    rm -f "$RESTORE_E2E_STATE_FILE"
    echo "E2E logs: $run_dir"
}
trap cleanup EXIT
trap 'exit 130' INT TERM

if [[ -z "${RESTORE_E2E_MONGO_URI:-}" ]]; then
    : "${MONGOD:?Set MONGOD to a native mongod binary, or RESTORE_E2E_MONGO_URI to local Mongo}"
    mongo_port=$(python3 - <<'PY'
import socket
with socket.socket() as s:
    s.bind(('127.0.0.1',0))
    print(s.getsockname()[1])
PY
)
    mkdir "$run_dir/mongo"
    "$MONGOD" --dbpath "$run_dir/mongo" --bind_ip 127.0.0.1 --port "$mongo_port" \
        --logpath "$run_dir/mongo.log" > "$run_dir/mongo-start.log" 2>&1 &
    mongo_pid=$!
    export RESTORE_E2E_MONGO_URI="mongodb://127.0.0.1:$mongo_port"
fi

cat > "$run_dir/server.init.gradle" <<'GRADLE'
allprojects {
    afterEvaluate {
        tasks.register("runRestoreE2EServer", JavaExec) {
            dependsOn tasks.named("testClasses")
            classpath = sourceSets.test.runtimeClasspath
            mainClass = "pl.cuyer.thedome.RestoreCredentialsE2EServer"
            javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(26) }
        }
    }
}
GRADLE
(
    cd "$THEDOME_DIR"
    exec ./gradlew -I "$run_dir/server.init.gradle" runRestoreE2EServer \
        --no-configuration-cache --console=plain
) > "$run_dir/server.log" 2>&1 &
server_pid=$!

for _ in {1..180}; do
    [[ -f "$RESTORE_E2E_STATE_FILE" ]] && break
    if ! kill -0 "$server_pid" 2>/dev/null; then
        tail -n 40 "$run_dir/server.log"
        exit 1
    fi
    sleep 1
done
if [[ ! -f "$RESTORE_E2E_STATE_FILE" ]]; then
    echo "Local E2E server did not become ready within 180 seconds"
    tail -n 40 "$run_dir/server.log"
    exit 1
fi

cd "$rusthub_dir"
if ! ./gradlew :shared:testAndroidHostTest --rerun-tasks \
    --tests 'pl.cuyer.rusthub.data.local.auth.RestoreCredentialsLocalE2ETest' \
    --console=plain > "$run_dir/client.log" 2>&1; then
    tail -n 50 "$run_dir/client.log"
    exit 1
fi
python3 - "$rusthub_dir/shared/build/test-results/testAndroidHostTest" <<'PY'
from pathlib import Path
import sys,xml.etree.ElementTree as ET
path=Path(sys.argv[1])/'TEST-pl.cuyer.rusthub.data.local.auth.RestoreCredentialsLocalE2ETest.xml'
suite=ET.parse(path).getroot()
assert suite.get('tests')=='1' and suite.get('failures')=='0' and suite.get('skipped')=='0',suite.attrib
print(suite.findtext('system-out',default=''))
print('Local restore E2E passed; Google device transfer and Play Integrity were simulated.')
PY
