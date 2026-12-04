#!/usr/bin/env bash
# Construit angeli.lib en un seul jar, en deux variantes :
#   target/angeli-lib-<version>.jar            classes angeli.lib seulement (Jdbi etc. à fournir par le projet utilisateur)
#   target/angeli-lib-<version>-with-deps.jar  classes angeli.lib + dépendances d'exécution (scope compile/runtime)
#
# Étapes :
#   1. lance le package.sh de chaque module qui en a un (modules lus dans le pom.xml racine) ;
#      si un module échoue, on continue et on le signale à la fin ;
#   2. fusionne les target/classes des modules (et, pour la 2e variante, les jars des dépendances).
#
# Les variables d'environnement sont transmises aux scripts des modules
# (ex. DB_URL, DB_USER, DB_PASSWORD pour fetcher).
# Code de sortie : 0 si tout a réussi, 1 si au moins un module a échoué (les jars sont produits quand même).

set -uo pipefail
cd "$(dirname "$0")"
ROOT="$(pwd)"

VERSION="$(sed -n 's#^    <version>\(.*\)</version>#\1#p' pom.xml | head -1)"
MODULES="$(sed -n 's#.*<module>\(.*\)</module>.*#\1#p' pom.xml)"
OUT="$ROOT/target"
JAR="$OUT/angeli-lib-$VERSION.jar"
FAT="$OUT/angeli-lib-$VERSION-with-deps.jar"

FAILED=()

echo "######## 1/2 Scripts des modules"
for m in $MODULES; do
    if [ -x "$m/package.sh" ]; then
        echo "######## $m/package.sh"
        if ! "./$m/package.sh"; then
            FAILED+=("$m")
            echo "######## $m : ÉCHEC (on continue)"
        fi
    else
        echo "######## $m : pas de package.sh, rien à lancer"
    fi
done

echo "######## 2/2 Fusion"
rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/fat"

DEPS=()
for m in $MODULES; do
    if [ -d "$m/target/classes" ] && [ -n "$(ls -A "$m/target/classes")" ]; then
        cp -r "$m/target/classes/." "$OUT/classes/"
        # Dépendances d'exécution du module (pas celles de test)
        mvn -q -f "$m/pom.xml" dependency:build-classpath \
            -DincludeScope=runtime -Dmdep.outputFile="$OUT/cp-$m.txt" || FAILED+=("$m (dépendances)")
        if [ -s "$OUT/cp-$m.txt" ]; then
            IFS=':' read -r -a cp <<< "$(cat "$OUT/cp-$m.txt")"
            DEPS+=("${cp[@]}")
        fi
    else
        echo "   $m : pas de classes compilées, ignoré"
    fi
done

# Variante 1 : classes angeli.lib seulement
jar --create --file "$JAR" -C "$OUT/classes" .
echo "   $JAR"

# Variante 2 : + dépendances (une même dépendance partagée par deux modules n'est extraite qu'une fois)
for d in $(printf '%s\n' "${DEPS[@]+"${DEPS[@]}"}" | sort -u); do
    tmp="$OUT/tmp-dep"
    rm -rf "$tmp" && mkdir -p "$tmp"
    (cd "$tmp" && jar --extract --file "$d")
    # Manifeste et signatures des dépendances : non repris (les signatures seraient invalides dans le jar fusionné)
    rm -f "$tmp/META-INF/MANIFEST.MF" "$tmp"/META-INF/*.SF "$tmp"/META-INF/*.RSA "$tmp"/META-INF/*.DSA "$tmp"/META-INF/*.EC
    # Fichiers META-INF/services : concaténés et non écrasés
    if [ -d "$tmp/META-INF/services" ]; then
        mkdir -p "$OUT/fat/META-INF/services"
        for s in "$tmp"/META-INF/services/*; do
            cat "$s" >> "$OUT/fat/META-INF/services/$(basename "$s")"
            echo >> "$OUT/fat/META-INF/services/$(basename "$s")"
        done
        rm -rf "$tmp/META-INF/services"
    fi
    cp -r "$tmp/." "$OUT/fat/"
done
rm -rf "$OUT/tmp-dep"
cp -r "$OUT/classes/." "$OUT/fat/"
jar --create --file "$FAT" -C "$OUT/fat" .
echo "   $FAT"
rm -rf "$OUT/classes" "$OUT/fat" "$OUT"/cp-*.txt

echo "######## Résultat"
if [ ${#FAILED[@]} -eq 0 ]; then
    echo "Tous les modules ont réussi."
    exit 0
fi
echo "Modules en échec : ${FAILED[*]} (jars produits quand même, voir les messages plus haut)"
exit 1
