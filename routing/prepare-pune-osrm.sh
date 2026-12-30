#!/usr/bin/env bash
set -euo pipefail

# Prepares Pune / Maharashtra OpenStreetMap data for OSRM (walking profile by default).
# Usage: ./routing/prepare-pune-osrm.sh [foot|car]

PROFILE="${1:-foot}"
DATA_DIR="$(cd "$(dirname "$0")" && pwd)/data"
PBF_FILE="${DATA_DIR}/maharashtra-latest.osm.pbf"
OSRM_BASE="${DATA_DIR}/pune-latest.osrm"

mkdir -p "${DATA_DIR}"

if [ ! -f "${PBF_FILE}" ]; then
  echo "Downloading Maharashtra OSM extract from Geofabrik..."
  curl -L -o "${PBF_FILE}" "https://download.geofabrik.de/asia/india/maharashtra-latest.osm.pbf"
fi

echo "Extracting OSRM graph with profile=${PROFILE}..."
docker run --rm -t -v "${DATA_DIR}:/data" ghcr.io/project-osrm/osrm-backend:latest \
  osrm-extract -p "/opt/${PROFILE}.lua" /data/maharashtra-latest.osm.pbf

mv "${DATA_DIR}/maharashtra-latest.osrm" "${OSRM_BASE}" 2>/dev/null || true
for f in "${DATA_DIR}"/maharashtra-latest.osrm.*; do
  [ -e "$f" ] && mv "$f" "${f/maharashtra-latest.osrm/pune-latest.osrm}"
done

echo "Partitioning and customizing OSRM graph..."
docker run --rm -t -v "${DATA_DIR}:/data" ghcr.io/project-osrm/osrm-backend:latest \
  osrm-partition /data/pune-latest.osrm
docker run --rm -t -v "${DATA_DIR}:/data" ghcr.io/project-osrm/osrm-backend:latest \
  osrm-customize /data/pune-latest.osrm

echo "OSRM data ready. Start with: docker compose --profile routing up -d osrm"
