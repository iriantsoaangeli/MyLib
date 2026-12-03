# angeli.lib.fetcher

Petite lib Java (Jdbi) pour lire les lignes d'une table : select all, select by id, order by, liste des colonnes.

## Build

```bash
mvn package          # -> target/fetcher-1.0.0-SNAPSHOT.jar
mvn install          # pour l'utiliser dans un autre projet Maven
```

Ou, pour tout faire d'un coup (jar + tests JUnit + test sur la vraie base `gestion_hr`, note sur 20 à la fin) :

```bash
./package.sh                       # connexion par défaut : postgres / postgres sur localhost:5432/gestion_hr
DB_PASSWORD=autre ./package.sh     # DB_URL, DB_USER, DB_PASSWORD modifiables
```

Dans le projet qui l'utilise :

```xml
<dependency>
    <groupId>angeli.lib</groupId>
    <artifactId>fetcher</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
<!-- + le driver JDBC de ta base, ex. org.postgresql:postgresql -->
```

Avec `mvn install`, Jdbi arrive tout seul par Maven. Si tu copies le jar à la main, ajoute aussi `jdbi3-core` (et ses dépendances) au classpath.

## Utilisation

```java
DBConnect db = new DBConnect("jdbc:postgresql://localhost:5432/mabase", "user", "mdp");
// ou : DBConnect.postgres("localhost", 5432, "mabase", "user", "mdp");
// db.getConnection() renvoie une java.sql.Connection (à fermer par l'appelant)

CommonFetcher f = new CommonFetcher(db, "client");        // clé primaire "id" par défaut
// new CommonFetcher(db, "client", "id_client");          // autre nom de clé

List<Map<String, Object>> tous = f.selectAll();           // lignes en Map (clés en minuscules)
List<Client> clients          = f.selectAll(Client.class); // lignes mappées sur un bean (setters)
Client c                      = f.selectById(3, Client.class);   // null si absent
List<Client> tries            = f.selectAllOrderBy("nom", true, Client.class);
List<String> colonnes         = f.getColumns();
```

Les noms de table et de colonne sont vérifiés (lettres, chiffres, `_`, `schema.table`) ; la colonne d'`ORDER BY` doit exister dans la table. Les erreurs SQL remontent en `JdbiException` (non vérifiée).

## Structure

```
src/main/java/angeli/lib/fetcher/DBConnect.java      connexion JDBC (URL, user, mdp) -> java.sql.Connection
src/main/java/angeli/lib/fetcher/CommonFetcher.java  les requêtes
src/test/java/angeli/lib/fetcher/CommonFetcherTest   tests sur H2 en mémoire
```
