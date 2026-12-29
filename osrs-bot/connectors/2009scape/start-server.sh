#!/usr/bin/env bash
# Starts your own copy of 2009scape with the bot connector loaded beside it.
# None of the server's files are changed.
set -euo pipefail

usage() {
	cat <<'HELP'
Usage: start-server.sh <2009scape folder> (--test | --player NAME) [--config FILE] [--port N]

  --test          control a temporary character that is never saved
  --player NAME   control this character while it is logged in
  --config FILE   server settings, relative to its Server folder
                  (default: worldprops/default.conf)
  --port N        where the bot connects (default: 43601)

Needs Java 11. Set JAVA_HOME if it is not your default Java.
HELP
	exit 1
}

here=$(cd "$(dirname "$0")" && pwd)
bot=$(cd "$here/../.." && pwd)
[ $# -ge 2 ] || usage
scape=$(cd "$1" && pwd)
shift

who=()
config=worldprops/default.conf
port=43601
while [ $# -gt 0 ]; do
	case $1 in
		--test) who=(-Dduskbot.testCharacter=true) ;;
		--player) [ $# -ge 2 ] || usage; who=("-Dduskbot.player=$2"); shift ;;
		--config) [ $# -ge 2 ] || usage; config=$2; shift ;;
		--port) [ $# -ge 2 ] || usage; port=$2; shift ;;
		*) usage ;;
	esac
	shift
done
[ ${#who[@]} -gt 0 ] || usage

java="${JAVA_HOME:+$JAVA_HOME/bin/}java"
if ! "$java" -version 2>&1 | grep -q 'version "11\.'; then
	echo "2009scape needs Java 11. Point JAVA_HOME at it." >&2
	exit 1
fi

jars=("$scape"/Server/target/*-with-dependencies.jar "$scape"/builddir/server.jar)
server=
for jar in "${jars[@]}"; do
	if [ -f "$jar" ]; then server=$jar; break; fi
done
if [ -z "$server" ]; then
	echo "Build the server first: run ./build -qg in $scape" >&2
	exit 1
fi

"$bot/gradlew" -p "$bot" -q :2009scape:jar "-PserverJar=$server"

token=$bot/token.txt
if [ ! -f "$token" ]; then
	(umask 077 && od -An -tx1 -N24 /dev/urandom | tr -d ' \n' > "$token")
	echo "Made a new secret in $token"
fi

cd "$scape/Server"
exec "$java" "-Dduskbot.tokenFile=$token" "${who[@]}" "-Dduskbot.port=$port" -Dnashorn.args=--no-deprecation-warning \
	-cp "$here/build/libs/osrs-bot-2009scape.jar:$server" core.Server "$config"
