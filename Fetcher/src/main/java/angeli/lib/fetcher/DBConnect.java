package angeli.lib.fetcher;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Paramètres de connexion à une base, et ouverture de connexions JDBC.
 *
 * <pre>
 * DBConnect db = new DBConnect("jdbc:postgresql://localhost:5432/mabase", "user", "mdp");
 * try (Connection c = db.getConnection()) { ... }
 * </pre>
 *
 * Le driver JDBC doit être présent dans le classpath du projet qui utilise la lib.
 */
public class DBConnect {

    private final String url;
    private final String user;
    private final String password;

    public DBConnect(String url, String user, String password) {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("L'URL JDBC est obligatoire");
        }
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /** Raccourci PostgreSQL : construit l'URL à partir de l'hôte, du port et du nom de base. */
    public static DBConnect postgres(String host, int port, String database, String user, String password) {
        return new DBConnect("jdbc:postgresql://" + host + ":" + port + "/" + database, user, password);
    }

    /** Raccourci MySQL / MariaDB. */
    public static DBConnect mysql(String host, int port, String database, String user, String password) {
        return new DBConnect("jdbc:mysql://" + host + ":" + port + "/" + database, user, password);
    }

    /** Ouvre une nouvelle connexion. L'appelant doit la fermer (try-with-resources). */
    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    public String getUrl() {
        return url;
    }

    public String getUser() {
        return user;
    }
}
