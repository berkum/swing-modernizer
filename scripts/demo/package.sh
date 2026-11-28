#!/usr/bin/env bash
# Packages the modernized application of a corpus app as a runnable bundle: dist/<app>-modernise.zip.
# Run after `modernize verify` (which builds the back-end jar with the front-end inside).
# Usage: scripts/demo/package.sh <app> <output directory>
set -euo pipefail

app="$1"
out="$2"
root="$(cd "$(dirname "$0")/../.." && pwd)"
run="$root/runs/$app"

case "$app" in
  projectlibre)
    samples="$root/corpus/projectlibre/projectlibre_build/resources/samples"
    sample_glob="*.mpp"
    licence="$root/corpus/projectlibre/projectlibre_build/license/license.txt"
    submodule="corpus/projectlibre"
    upstream="https://sourceforge.net/projects/projectlibre/"
    spdx="CPAL-1.0"
    ;;
  openrocket)
    samples="$root/corpus/openrocket/core/src/main/resources/datafiles/examples"
    sample_glob="*.ork"
    licence="$root/corpus/openrocket/LICENSE.TXT"
    submodule="corpus/openrocket"
    upstream="https://github.com/openrocket/openrocket"
    spdx="GPL-3.0-or-later"
    ;;
  *)
    echo "Unknown application: $app" >&2
    exit 2
    ;;
esac

jar="$(find "$run/05-generate/backend/build/libs" -name '*.jar' ! -name '*-plain.jar' | head -1)"
if [ -z "$jar" ]; then
  echo "No back-end jar in $run/05-generate/backend/build/libs: run modernize verify first" >&2
  exit 1
fi

bundle="$out/$app-modernise"
rm -rf "$bundle"
mkdir -p "$bundle/exemples"
# Spring Boot's extracted layout (application JAR + lib/), as modernize verify runs it: old code that
# locates its own JAR file to read its resources fails inside the nested JARs of an uber JAR
java -Djarmode=tools -jar "$jar" extract --destination "$bundle/app" --application-filename "$app-modernise.jar"
find "$samples" -maxdepth 1 -name "$sample_glob" -exec cp {} "$bundle/exemples/" \;
cp "$licence" "$bundle/LICENCE-$app.txt"
cp "$run/06-verify/verification.md" "$bundle/" 2>/dev/null || true
cp "$run/metrics-report.md" "$bundle/" 2>/dev/null || true

# JVM options of the original application (the generated jvm.options), on one line
options="$(tr '\n' ' ' < "$run/05-generate/backend/jvm.options" | tr -d '"')"

cat > "$bundle/start.sh" <<EOF
#!/usr/bin/env sh
# Starts the modernized $app on http://localhost:\${PORT:-8080} (Java 21 required)
cd "\$(dirname "\$0")"
exec java $options -jar app/$app-modernise.jar --server.port="\${PORT:-8080}"
EOF
chmod +x "$bundle/start.sh"

cat > "$bundle/start.bat" <<EOF
@echo off
rem Starts the modernized $app on http://localhost:8080 (Java 21 required)
cd /d "%~dp0"
if "%PORT%"=="" set PORT=8080
java $options -jar app\\$app-modernise.jar --server.port=%PORT%
EOF

commit="$(git -C "$root/$submodule" rev-parse HEAD)"
tool_commit="$(git -C "$root" rev-parse HEAD)"
cat > "$bundle/SOURCES.md" <<EOF
# $app, modernisé par Swing Modernizer

Ce paquet contient du code de **$app**, distribué sous licence **$spdx** (texte complet : \`LICENCE-$app.txt\`).
Le back-end reprend son code métier sans modification, derrière une API REST Spring Boot ; le front-end React est généré.

- Sources de l'application d'origine : $upstream, commit \`$commit\`.
- Sources de l'outil et du code généré : https://github.com/berkum/swing-modernizer, commit \`$tool_commit\`
  (\`runs/$app/\` pour le code généré, \`$submodule\` pour l'application d'origine).
- Preuve d'équivalence refaite par la CI : \`verification.md\`. Taux de conversion : \`metrics-report.md\`.

Lancer : \`./start.sh\` (ou \`start.bat\`), puis ouvrir http://localhost:8080. L'onglet **Scénarios** rejoue
un fichier du dossier \`exemples/\` sur le code d'origine extrait.
EOF

(cd "$out" && rm -f "$app-modernise.zip" && zip -qr "$app-modernise.zip" "$app-modernise")
echo "Bundle: $out/$app-modernise.zip"
