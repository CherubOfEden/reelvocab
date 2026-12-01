#!/bin/sh
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
APP_ROOT="$SCRIPT_DIR"
exec java -jar "${APP_ROOT}/gradle/lib/gradle-launcher.jar" "$@"
