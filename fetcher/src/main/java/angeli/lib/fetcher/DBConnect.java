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

    /**
     * Mémorise les paramètres ; aucune connexion n'est ouverte ici.
     *
     * @param url      URL JDBC, ex. {@code jdbc:postgresql://localhost:5432/mabase}
     * @param user     utilisateur
     * @param password mot de passe
     * @throws IllegalArgumentException si l'URL est vide ou {@code null}
     */
    public DBConnect(String url, String user, String password) {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("L'URL JDBC est obligatoire");
        }
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /**
     * Raccourci PostgreSQL : construit l'URL à partir de l'hôte, du port et du nom de base.
     *
     * @param host     hôte, ex. {@code localhost}
     * @param port     port, ex. 5432
     * @param database nom de la base
     * @param user     utilisateur
     * @param password mot de passe
     * @return les paramètres de connexion
     */
    public static DBConnect postgres(String host, int port, String database, String user, String password) {
        return new DBConnect("jdbc:postgresql://" + host + ":" + port + "/" + database, user, password);
    }

    /**
     * Raccourci MySQL / MariaDB : construit l'URL à partir de l'hôte, du port et du nom de base.
     *
     * @param host     hôte, ex. {@code localhost}
     * @param port     port, ex. 3306
     * @param database nom de la base
     * @param user     utilisateur
     * @param password mot de passe
     * @return les paramètres de connexion
     */
    public static DBConnect mysql(String host, int port, String database, String user, String password) {
        return new DBConnect("jdbc:mysql://" + host + ":" + port + "/" + database, user, password);
    }

    /**
     * Ouvre une nouvelle connexion. L'appelant doit la fermer (try-with-resources).
     *
     * @return une connexion ouverte
     * @throws SQLException si la connexion échoue (base injoignable, identifiants, driver absent)
     */
    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    /**
     * URL JDBC.
     *
     * @return l'URL donnée au constructeur
     */
    public String getUrl() {
        return url;
    }

    /**
     * Utilisateur de connexion.
     *
     * @return l'utilisateur donné au constructeur
     */
    public String getUser() {
        return user;
    }
}
