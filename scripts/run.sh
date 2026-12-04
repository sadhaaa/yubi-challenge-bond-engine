#!/bin/sh
# POSIX sh port of scripts/make-run.ps1.
# Builds the image, starts the container, waits for readiness, smoke-calls each
# endpoint using the files in data/, prints the recorded benchmark summary, and
# always stops and removes the container on exit.
set -eu

HOST_PORT="${1:-8080}"
CONTAINER_NAME="${2:-bond-engine-smoke}"
IMAGE_NAME="${3:-bond-engine:1.0.0}"

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
PROJECT_ROOT=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
DATA_ROOT="$PROJECT_ROOT/data"

CONTAINER_STARTED=0

cleanup() {
    if [ "$CONTAINER_STARTED" -eq 1 ]; then
        if ! docker rm --force "$CONTAINER_NAME" >/dev/null 2>&1; then
            echo "WARNING: Could not remove container $CONTAINER_NAME." >&2
        fi
    fi
}
trap cleanup EXIT INT TERM

invoke_sample_request() {
    endpoint="$1"
    request_file="$2"
    wait_for_application="${3:-0}"

    echo "=== POST $endpoint ==="

    set -- run --rm \
        --network "container:$CONTAINER_NAME" \
        --mount "type=bind,source=$DATA_ROOT,target=/requests,readonly" \
        curlimages/curl:8.12.1 \
        --silent --show-error --fail-with-body

    if [ "$wait_for_application" -eq 1 ]; then
        set -- "$@" --retry 30 --retry-connrefused --retry-delay 1 --retry-max-time 60
    fi

    set -- "$@" \
        -H "Content-Type: application/json" \
        --data-binary "@/requests/$request_file" \
        "http://127.0.0.1:8080$endpoint"

    docker "$@"
}

docker build --tag "$IMAGE_NAME" "$PROJECT_ROOT"

docker rm --force "$CONTAINER_NAME" >/dev/null 2>&1 || true

docker run --detach \
    --name "$CONTAINER_NAME" \
    --publish "${HOST_PORT}:8080" \
    "$IMAGE_NAME"

CONTAINER_STARTED=1

invoke_sample_request "/price" "sample-price.json" 1
invoke_sample_request "/risk" "sample-risk.json"
invoke_sample_request "/yield" "sample-yield.json"
invoke_sample_request "/elasticity" "sample-elasticity.json"
invoke_sample_request "/price/batch" "sample-batch.json"
invoke_sample_request "/curve/price" "sample-curve-price.json"
invoke_sample_request "/spread/z" "sample-zspread.json"

echo "=== Recorded JMH benchmark summary ==="
cat "$PROJECT_ROOT/data/benchmark-summary.txt"
