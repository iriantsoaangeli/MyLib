#!/usr/bin/env bash
# Génère la documentation HTML de angeli.lib avec l'outil javadoc du JDK.
#
#   ./doc.sh            -> doc/index.html
#
# Étapes :
#   1. lit les modules dans le pom.xml racine ;
#   2. récupère le classpath d'exécution de chaque module (ex. Jdbi pour fetcher),
#      nécessaire pour que javadoc résolve les types des dépendances ;
#   3. lance javadoc sur les sources (src/main/java) de tous les modules : une seule doc pour toute la lib.
#
# Le dossier doc/ est effacé puis recréé à chaque lancement.

set -euo pipefail
cd "$(dirname "$0")"
ROOT="$(pwd)"

VERSION="$(sed -n 's#^    <version>\(.*\)</version>#\1#p' pom.xml | head -1)"
MODULES="$(sed -n 's#.*<module>\(.*\)</module>.*#\1#p' pom.xml)"
OUT="$ROOT/doc"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

SOURCEPATH=()
CLASSPATH=()
for m in $MODULES; do
    if [ ! -d "$m/src/main/java" ]; then
        echo "   $m : pas de sources, ignoré"
        continue
    fi
    SOURCEPATH+=("$ROOT/$m/src/main/java")
    mvn -q -f "$m/pom.xml" dependency:build-classpath \
        -DincludeScope=runtime -Dmdep.outputFile="$TMP/cp-$m.txt"
    if [ -s "$TMP/cp-$m.txt" ]; then
        CLASSPATH+=("$(cat "$TMP/cp-$m.txt")")
    fi
done

if [ ${#SOURCEPATH[@]} -eq 0 ]; then
    echo "Aucune source trouvée." >&2
    exit 1
fi

rm -rf "$OUT"
javadoc \
    -d "$OUT" \
    -sourcepath "$(IFS=:; echo "${SOURCEPATH[*]}")" \
    -classpath "$(IFS=:; echo "${CLASSPATH[*]+"${CLASSPATH[*]}"}")" \
    -subpackages angeli \
    -encoding UTF-8 -docencoding UTF-8 -charset UTF-8 \
    -windowtitle "angeli.lib $VERSION" \
    -doctitle "angeli.lib $VERSION" \
    -Xdoclint:all \
    -quiet

echo "Doc générée : $OUT/index.html"
