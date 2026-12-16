#!/usr/bin/env bash
# Copyright (c) 2026 Eclipse RDF4J contributors.
# SPDX-License-Identifier: BSD-3-Clause
# AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
#
# Generates a BSBM dataset with the official BSBM data generator (bsbmtools 0.2), for use with
#   --workloads 'bsbm-explore:file?path=<output dir>/dataset.nt'   (also bsbm-bi:file)
# With an update transaction count, it also writes dataset_update.nt for the Explore and Update use case:
#   --workloads 'bsbm-explore-update:file?path=<dir>/dataset.nt&updates=<dir>/dataset_update.nt'
# Each update transaction adds one new product with its offers and reviews; one Explore and Update mix uses two.
# The generator's output is deterministic: the same arguments give the same files.
#
# The bsbmtools 0.2 release is licensed under GPL-3.0 (later SVN revisions are Apache-2.0). This script downloads it
# into the cache and runs it; nothing from it is added to this repository.
#
# Usage: scripts/bsbm-generate.sh <product count> [output dir] [update transactions]
set -euo pipefail

PRODUCTS=${1:?usage: $0 <product count> [output dir] [update transactions]}
UPDATES=${3:-0}
CACHE=${RDF4J_BENCHMARKS_CACHE:-$HOME/.cache/rdf4j-benchmarks}
if [ "$UPDATES" -gt 0 ]; then
  OUT=${2:-$CACHE/bsbm/bsbm-$PRODUCTS-u$UPDATES}
else
  OUT=${2:-$CACHE/bsbm/bsbm-$PRODUCTS}
fi
URL='https://sourceforge.net/projects/bsbmtools/files/bsbmtools/bsbmtools-0.2/bsbmtools-v0.2.zip/download'
SHA256='40f5e59baadec3af0014b7647989d3e0fc0476af25e84a4bc9d7f8cd81520aaa'
TOOLS=$CACHE/tools/bsbmtools-0.2

if [ ! -d "$TOOLS" ]; then
  mkdir -p "$CACHE/tools"
  ZIP=$(mktemp "$CACHE/tools/bsbmtools.XXXXXX.zip")
  trap 'rm -f "$ZIP"' EXIT
  curl -fsSL -o "$ZIP" "$URL"
  echo "$SHA256  $ZIP" | sha256sum -c --quiet -
  unzip -q "$ZIP" -d "$CACHE/tools"
fi

mkdir -p "$OUT"
cd "$OUT"
# The generator reads its word lists from the working directory.
cp "$TOOLS/titlewords.txt" "$TOOLS/givennames.txt" .
if [ "$UPDATES" -gt 0 ]; then
  # The generator takes the update products from the product count: generate PRODUCTS + UPDATES products so that the
  # base dataset keeps PRODUCTS of them.
  java -Xmx2g -cp "$TOOLS/lib/bsbm.jar:$TOOLS/lib/jdom.jar:$TOOLS/lib/log4j-1.2.12.jar:$TOOLS/lib/ssj.jar" \
    benchmark.generator.Generator -pc "$((PRODUCTS + UPDATES))" -s nt -fn dataset -dir td_data \
    -ud -tc "$UPDATES" -ufn dataset_update
else
  java -Xmx2g -cp "$TOOLS/lib/bsbm.jar:$TOOLS/lib/jdom.jar:$TOOLS/lib/log4j-1.2.12.jar:$TOOLS/lib/ssj.jar" \
    benchmark.generator.Generator -pc "$PRODUCTS" -s nt -fn dataset -dir td_data
fi
rm -f titlewords.txt givennames.txt
echo "Generated $OUT/dataset.nt"
echo "Use: --workloads 'bsbm-explore:file?path=$OUT/dataset.nt'"
if [ "$UPDATES" -gt 0 ]; then
  echo "     --workloads 'bsbm-explore-update:file?path=$OUT/dataset.nt&updates=$OUT/dataset_update.nt'"
fi
