#!/usr/bin/env bash
# Construit le jar, lance les tests JUnit (H2) puis le test Java sur la vraie base PostgreSQL.
# Termine par la note sur 20.
#
# Connexion (variables d'environnement, valeurs par défaut entre crochets) :
#   DB_URL       [jdbc:postgresql://localhost:5432/gestion_hr]
#   DB_USER      [postgres]
#   DB_PASSWORD  [postgres]
# Exemple : DB_PASSWORD=monmdp ./package.sh

set -euo pipefail
cd "$(dirname "$0")"

export DB_URL="${DB_URL:-jdbc:postgresql://localhost:5432/gestion_hr}"
export DB_USER="${DB_USER:-postgres}"
export DB_PASSWORD="${DB_PASSWORD:-postgres}"

JAR=target/fetcher-1.0.0-SNAPSHOT.jar
OUT=target/test-pg

echo "== 1/3 Build du jar + tests JUnit"
if ! mvn -q clean package; then
    echo "RESULTAT : le build ou les tests JUnit ont échoué, jar non produit."
    exit 1
fi
echo "   $JAR OK"

echo "== 2/3 Compilation de Test/FetcherTest.java"
# Classpath = jar + Jdbi + driver PostgreSQL (pris dans le dépôt Maven local)
mvn -q dependency:build-classpath -Dmdep.includeScope=test -Dmdep.outputFile=target/classpath.txt
CP="$JAR:$(cat target/classpath.txt)"
mkdir -p "$OUT"
javac -cp "$CP" -d "$OUT" Test/FetcherTest.java

echo "== 3/3 Test sur la base"
# set +e : on veut afficher la note même si le test échoue
set +e
java -cp "$OUT:$CP" FetcherTest
STATUS=$?
set -e

exit $STATUS
