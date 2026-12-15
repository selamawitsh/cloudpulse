#!/usr/bin/env bash
# Usage: ./dev.sh [run|test]
set -euo pipefail

cd "$(dirname "$0")/backend"

case "${1:-run}" in
  run)
    set -a
    source ../.env.local
    set +a
    ./mvnw spring-boot:run
    ;;
  test)
    ./mvnw test
    ;;
  *)
    echo "Usage: ./dev.sh [run|test]"
    exit 1
    ;;
esac
