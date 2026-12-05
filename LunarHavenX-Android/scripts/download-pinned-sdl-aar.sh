#!/usr/bin/env bash
set -euo pipefail

readonly UPSTREAM_COMMIT="9423d6054115767b56de7ed0b83ed18fc1eba3c2"
readonly UPSTREAM_BLOB_SHA="4b83457a47727cf4747e7da105f8614291670838"
readonly EXPECTED_SIZE="4064412"
readonly UPSTREAM_PATH="app_pojavlauncher/libs/SDL-release.aar"
readonly UPSTREAM_URL="https://raw.githubusercontent.com/AngelAuraMC/Amethyst-Android/${UPSTREAM_COMMIT}/${UPSTREAM_PATH}"
readonly DESTINATION="LunarHavenX-Android/app/libs/SDL-release.aar"

tmp_file="$(mktemp)"
trap 'rm -f "$tmp_file"' EXIT

echo "Baixando SDL AAR do commit upstream fixado..."
curl --fail --location --retry 3 --retry-delay 2 --connect-timeout 20 --max-time 180 \
  "$UPSTREAM_URL" --output "$tmp_file"

actual_size="$(wc -c < "$tmp_file" | tr -d '[:space:]')"
if [[ "$actual_size" != "$EXPECTED_SIZE" ]]; then
  echo "::error::Tamanho do AAR divergente: esperado $EXPECTED_SIZE, recebido $actual_size"
  exit 1
fi

actual_blob_sha="$(git hash-object "$tmp_file")"
if [[ "$actual_blob_sha" != "$UPSTREAM_BLOB_SHA" ]]; then
  echo "::error::Git blob SHA do AAR divergente: $actual_blob_sha"
  exit 1
fi

unzip -tq "$tmp_file"
mkdir -p "$(dirname "$DESTINATION")"
install -m 0644 "$tmp_file" "$DESTINATION"

echo "SDL AAR verificado e instalado em $DESTINATION"
echo "Commit: $UPSTREAM_COMMIT"
echo "Git blob SHA: $actual_blob_sha"
echo "Tamanho: $actual_size bytes"
