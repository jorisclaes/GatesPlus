#!/usr/bin/env bash
# Runs the test suites side by side and prints a short summary.
#
#   run-tests.sh          unit tests + headless game tests + real client (opens a window) + coverage
#   run-tests.sh unit     only the given suites: unit, server, client
set -uo pipefail
cd "$(dirname "$0")/../../../.."

[[ $# -eq 0 ]] && set -- unit server client
tasks=()
for suite in "$@"; do
	case "$suite" in
		unit) tasks+=(test) ;;
		server) tasks+=(runGameTest) ;;
		client) tasks+=(runClientGameTest) ;;
		*) echo "unknown suite: $suite (unit, server, client)" >&2; exit 2 ;;
	esac
done

mkdir -p build
log=build/run-tests.log
start=$SECONDS
timeout 300 ./gradlew --continue "${tasks[@]}" coverage > "$log" 2>&1
code=$?

sed 's/\x1b\[[0-9;]*m//g' "$log" | grep -E 'error:|GAME TESTS COMPLETE|required test|   - gatesplus-gametest|^[A-Za-z]+Test > .*FAILED|^(Caused by: )?java.lang.AssertionError|^BUILD|^> Task .*FAILED' | sort -u
echo "exit code $code after $((SECONDS - start)) s; full log: $log"
[[ " $* " == *" client "* ]] && ls build/run/clientGameTest/screenshots/*.png 2>/dev/null
exit $code
