#!/usr/bin/env bash
# Demo Codespace: `download` fetches the bundles of the latest release, `start` starts the applications.
set -euo pipefail

cd "$(dirname "$0")/.."
# Inside the workspace, so that the example files show in the explorer (and can be downloaded); gitignored
demo="$PWD/demo"
release="https://github.com/berkum/swing-modernizer/releases/latest/download"
apps=("openrocket:8081" "projectlibre:8080")

case "${1:-}" in
  download)
    mkdir -p "$demo"
    for entry in "${apps[@]}"; do
      app="${entry%%:*}"
      curl -fsSL -o "$demo/$app.zip" "$release/$app-modernise.zip"
      unzip -qo "$demo/$app.zip" -d "$demo"
    done
    ;;
  start)
    for entry in "${apps[@]}"; do
      app="${entry%%:*}"
      port="${entry##*:}"
      if ! curl -fs "http://localhost:$port/api/application" > /dev/null 2>&1; then
        PORT="$port" nohup "$demo/$app-modernise/start.sh" > "$demo/$app.log" 2>&1 &
      fi
    done
    echo "Démarrage : OpenRocket sur le port 8081, ProjectLibre sur le port 8080 (journaux dans demo/*.log)."
    echo "Fichiers d'exemple : demo/<application>-modernise/exemples/"
    ;;
  *)
    echo "Usage: demo.sh download|start" >&2
    exit 2
    ;;
esac
