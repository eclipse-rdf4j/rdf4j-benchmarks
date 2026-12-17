#!/usr/bin/env bash
# Copyright (c) 2026 Eclipse RDF4J contributors.
# SPDX-License-Identifier: BSD-3-Clause
# AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
#
# Generates a Sparqloscope query set for one dataset, for the workload-sparqloscope module.
#
# Sparqloscope (https://github.com/ad-freiburg/sparqloscope, Apache-2.0) instantiates about 100 query templates with
# predicates, resources and values that it picks from the dataset by running queries against a SPARQL endpoint. This
# script indexes the dataset with QLever in Docker, runs the Sparqloscope generator against it, and writes the query
# set with a header that records the dataset checksum and the tool versions. The benchmark itself never needs QLever
# or Python: the generated YAML file is committed.
#
# Pinned: the Sparqloscope commit, the QLever image digest and the Python packages. scripts/sparqloscope/ holds a
# small patch to the Sparqloscope templates (an integer cast that current QLever versions need) and the prefixes that
# the generated queries use for BSBM data (set PREFIXES=<file> for other data).
#
# Needs Linux (QLever must reach the generator on localhost through the host network), Docker, git, python3, curl.
#
# Usage: scripts/sparqloscope-generate.sh <dataset file (.nt, .ttl, optionally .gz)> <set name> [output file]
#   e.g. scripts/sparqloscope-generate.sh ~/.cache/rdf4j-benchmarks/bsbm/bsbm-10000/dataset.nt bsbm-10000
set -euo pipefail

DATASET=${1:?usage: $0 <dataset file> <set name> [output file]}
NAME=${2:?usage: $0 <dataset file> <set name> [output file]}
REPO=$(cd "$(dirname "$0")/.." && pwd)
OUT=${3:-$REPO/workload-sparqloscope/src/main/resources/org/eclipse/rdf4j/benchmarks/workload/sparqloscope/$NAME.yaml}
CACHE=${RDF4J_BENCHMARKS_CACHE:-$HOME/.cache/rdf4j-benchmarks}

SPARQLOSCOPE_COMMIT=61ad92f7ae3de202580ab6112aa4f08001990f56
QLEVER_IMAGE=adfreiburg/qlever@sha256:a086a90c91fa3949650d25d7aaca49079ef12ffeca3332b6e6d174110ecdd7d1
QLEVER_PORT=${QLEVER_PORT:-7019}
SERVICE_PORT=${SERVICE_PORT:-8000}
# The prefixes the generated queries use (one "PREFIX p: <iri>" per line); the default fits BSBM data.
PREFIXES=${PREFIXES:-$REPO/scripts/sparqloscope/bsbm-prefixes.txt}

[[ "$NAME" =~ ^[A-Za-z0-9._-]+$ ]] || { echo "Set name must match [A-Za-z0-9._-]+" >&2; exit 1; }
DATASET=$(realpath "$DATASET")
[ -f "$DATASET" ] || { echo "Dataset not found: $DATASET" >&2; exit 1; }

# Sparqloscope at the pinned commit, with the template patch, and a virtual environment for its dependencies; set up
# again when the patch changes.
TOOLS=$CACHE/tools/sparqloscope-${SPARQLOSCOPE_COMMIT:0:12}
PATCH=$REPO/scripts/sparqloscope/query-templates.patch
PATCH_SHA256=$(sha256sum "$PATCH" | cut -d' ' -f1)
if [ "$(cat "$TOOLS/.ready" 2>/dev/null)" != "$PATCH_SHA256" ]; then
  rm -rf "$TOOLS"
  git clone -q https://github.com/ad-freiburg/sparqloscope.git "$TOOLS"
  git -C "$TOOLS" checkout -q "$SPARQLOSCOPE_COMMIT"
  git -C "$TOOLS" apply "$PATCH"
  python3 -m venv "$TOOLS/.venv"
  "$TOOLS/.venv/bin/pip" install -q argcomplete==3.9.1 PyYAML==6.0.5 termcolor==3.4.0
  echo "$PATCH_SHA256" > "$TOOLS/.ready"
fi

echo "Computing the dataset checksum ..."
SHA256=$(sha256sum "$DATASET" | cut -d' ' -f1)

WORK=$(mktemp -d "${TMPDIR:-/tmp}/sparqloscope-$NAME.XXXXXX")
CONTAINER=sparqloscope-qlever-$$
cleanup() {
  docker rm -f "$CONTAINER" >/dev/null 2>&1 || true
  rm -rf "$WORK"
}
trap cleanup EXIT

INPUT=input/$(basename "$DATASET")
case "$DATASET" in
  *.gz) CAT="zcat $INPUT" ;;
  *) CAT="cat $INPUT" ;;
esac
mkdir -p "$WORK/index/input" "$WORK/generator"
# Create the mount point ourselves; otherwise Docker creates it owned by root and the cleanup cannot remove it.
touch "$WORK/index/$INPUT"
cat > "$WORK/index/Qleverfile" <<EOF
[data]
NAME         = $NAME
DESCRIPTION  = $NAME

[index]
INPUT_FILES     = $INPUT
CAT_INPUT_FILES = $CAT
SETTINGS_JSON   = { "num-triples-per-batch": 1000000, "group-by-hash-map-enabled": true }

[server]
PORT               = $QLEVER_PORT
ACCESS_TOKEN       = sparqloscope-generate
MEMORY_FOR_QUERIES = 4G
CACHE_MAX_SIZE     = 1G
TIMEOUT            = 3600s

[runtime]
SYSTEM = native
EOF

qlever() {
  docker run --rm -u "$(id -u):$(id -g)" -v "$WORK/index:/data" -v "$DATASET:/data/$INPUT:ro" -w /data \
    "$QLEVER_IMAGE" -c "$1"
}

echo "Indexing $DATASET with QLever ..."
qlever "qlever index" > "$WORK/index.log" 2>&1 || { tail -20 "$WORK/index.log" >&2; exit 1; }

echo "Starting QLever on port $QLEVER_PORT ..."
docker run -d --name "$CONTAINER" --network host -u "$(id -u):$(id -g)" -v "$WORK/index:/data" \
  -w /data "$QLEVER_IMAGE" \
  -c "qlever start && tail -f $NAME.server-log.txt" > /dev/null
for _ in $(seq 1 120); do
  if curl -fs "http://localhost:$QLEVER_PORT" -H 'Accept: application/sparql-results+json' \
      --data-urlencode 'query=ASK { ?s ?p ?o }' > /dev/null 2>&1; then
    break
  fi
  sleep 1
done
# The settings Sparqloscope's setup guide asks for; strip-columns=false keeps the generator's SERVICE results working
# with current QLever versions.
for setting in group-by-hash-map-enabled=true default-query-timeout=24h service-max-value-rows=0 \
    cache-service-results=true strip-columns=false; do
  docker exec -w /data "$CONTAINER" bash --login -c "qlever settings $setting" > /dev/null
done

echo "Generating the queries (this runs the placeholder queries on QLever) ..."
# A fixed hash seed makes the order of the PREFIX lines, which the generator collects in a set, reproducible.
(cd "$WORK/generator" && env -u PYTHONPATH -u PYTHONSTARTUP PYTHONHASHSEED=0 \
  "$TOOLS/.venv/bin/python" -s -P "$TOOLS/generate-benchmark.py" \
  --query-templates "$TOOLS/query-templates.yaml" \
  --sparql-endpoint "http://localhost:$QLEVER_PORT" \
  --port "$SERVICE_PORT" --external-url "http://localhost:$SERVICE_PORT" \
  --prefix-definitions "$(cat "$PREFIXES")" \
  --kg-name "$NAME" --kg-title "$NAME" > generate.log 2>&1) \
  || { tail -20 "$WORK/generator/generate.log" >&2; exit 1; }
grep -E '^Error|Queries written' "$WORK/generator/generate.log" >&2 || true

mkdir -p "$(dirname "$OUT")"
"$TOOLS/.venv/bin/python" -I "$REPO/scripts/sparqloscope/finish.py" "$TOOLS/query-templates.yaml" \
  "$WORK/generator/$NAME.benchmark.yaml" "$OUT" "$(basename "$DATASET")" "$SHA256" "$SPARQLOSCOPE_COMMIT" "$QLEVER_IMAGE"
echo "Wrote $OUT"
