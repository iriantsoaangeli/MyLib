package angeli.lib.fetcher;

import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.jdbi.v3.core.Jdbi;
import org.jdbi.v3.core.result.ResultIterable;
import org.jdbi.v3.core.statement.Query;

/**
 * Lit les lignes d'une table avec Jdbi.
 *
 * Deux façons de récupérer les lignes :
 * <ul>
 *   <li>sans classe : chaque ligne est une Map colonne -&gt; valeur (clés en minuscules, règle Jdbi) ;</li>
 *   <li>avec une classe (bean avec setters) : chaque ligne est mappée sur un objet de cette classe.</li>
 * </ul>
 *
 * <pre>
 * CommonFetcher f = new CommonFetcher(db, "client");           // clé primaire "id"
 * List&lt;Map&lt;String, Object&gt;&gt; tous = f.selectAll();
 * List&lt;Client&gt; clients = f.selectAll(Client.class);
 * Client un = f.selectById(3, Client.class);
 * List&lt;Client&gt; tries = f.selectAllOrderBy("nom", true, Client.class);
 * List&lt;String&gt; cols = f.getColumns();
 * </pre>
 *
 * Les erreurs SQL remontent en {@link org.jdbi.v3.core.JdbiException} (non vérifiée).
 */
public class CommonFetcher {

    // Les noms de table/colonne ne peuvent pas être liés comme paramètres : on les filtre pour éviter l'injection SQL.
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)?");

    private final Jdbi jdbi;
    private final String tableName;
    private final String idColumn;

    /**
     * Lecteur sur {@code tableName}, de clé primaire {@code id}.
     *
     * @param db        connexion à la base
     * @param tableName nom de la table (lettres, chiffres, _ ; préfixe de schéma accepté : {@code schema.table})
     * @throws IllegalArgumentException si {@code db} est {@code null} ou si le nom de table est invalide
     */
    public CommonFetcher(DBConnect db, String tableName) {
        this(db, tableName, "id");
    }

    /**
     * Lecteur sur {@code tableName}, de clé primaire {@code idColumn}.
     * Les noms sont filtrés (lettres, chiffres, _) pour éviter l'injection SQL.
     *
     * @param db        connexion à la base
     * @param tableName nom de la table (préfixe de schéma accepté : {@code schema.table})
     * @param idColumn  nom de la colonne clé primaire
     * @throws IllegalArgumentException si {@code db} est {@code null} ou si un nom est invalide
     */
    public CommonFetcher(DBConnect db, String tableName, String idColumn) {
        if (db == null) {
            throw new IllegalArgumentException("DBConnect est obligatoire");
        }
        // Jdbi demande une connexion à DBConnect pour chaque requête et la referme ensuite.
        this.jdbi = Jdbi.create(db::getConnection);
        this.tableName = checkIdentifier(tableName, "table");
        this.idColumn = checkIdentifier(idColumn, "colonne id");
    }

    // ----- select all -----

    /**
     * Toutes les lignes, en Map.
     *
     * @return une Map colonne -&gt; valeur par ligne (clés en minuscules)
     */
    public List<Map<String, Object>> selectAll() {
        return jdbi.withHandle(h -> h.createQuery(sqlAll()).mapToMap().list());
    }

    /**
     * Toutes les lignes, mappées sur {@code type}.
     *
     * @param <T>  type d'arrivée
     * @param type classe d'arrivée : bean avec setters, ou type simple (String, Integer...) pour la 1re colonne
     * @return un objet par ligne
     */
    public <T> List<T> selectAll(Class<T> type) {
        return jdbi.withHandle(h -> mapTo(h.createQuery(sqlAll()), type).list());
    }

    // ----- select by id -----

    /**
     * La ligne dont la clé vaut {@code id}.
     *
     * @param id valeur de la clé primaire
     * @return la ligne en Map, ou {@code null} si elle n'existe pas
     */
    public Map<String, Object> selectById(Object id) {
        return jdbi.withHandle(h -> h.createQuery(sqlById()).bind("id", id).mapToMap().findOne().orElse(null));
    }

    /**
     * La ligne dont la clé vaut {@code id}, mappée sur {@code type}.
     *
     * @param <T>  type d'arrivée
     * @param id   valeur de la clé primaire
     * @param type classe d'arrivée (voir {@link #selectAll(Class)})
     * @return l'objet, ou {@code null} si la ligne n'existe pas
     */
    public <T> T selectById(Object id, Class<T> type) {
        return jdbi.withHandle(h -> mapTo(h.createQuery(sqlById()).bind("id", id), type).findOne().orElse(null));
    }

    // ----- order by -----

    /**
     * Toutes les lignes triées par {@code column}.
     *
     * @param column    colonne de tri (insensible à la casse, doit exister dans la table)
     * @param ascending {@code true} : croissant ; {@code false} : décroissant
     * @return les lignes en Map, triées
     * @throws IllegalArgumentException si la colonne n'existe pas
     */
    public List<Map<String, Object>> selectAllOrderBy(String column, boolean ascending) {
        String sql = sqlOrderBy(column, ascending);
        return jdbi.withHandle(h -> h.createQuery(sql).mapToMap().list());
    }

    /**
     * Toutes les lignes triées par {@code column}, ordre croissant.
     *
     * @param column colonne de tri (insensible à la casse, doit exister dans la table)
     * @return les lignes en Map, triées
     * @throws IllegalArgumentException si la colonne n'existe pas
     */
    public List<Map<String, Object>> selectAllOrderBy(String column) {
        return selectAllOrderBy(column, true);
    }

    /**
     * Toutes les lignes triées par {@code column}, mappées sur {@code type}.
     *
     * @param <T>       type d'arrivée
     * @param column    colonne de tri (insensible à la casse, doit exister dans la table)
     * @param ascending {@code true} : croissant ; {@code false} : décroissant
     * @param type      classe d'arrivée (voir {@link #selectAll(Class)})
     * @return un objet par ligne, triés
     * @throws IllegalArgumentException si la colonne n'existe pas
     */
    public <T> List<T> selectAllOrderBy(String column, boolean ascending, Class<T> type) {
        String sql = sqlOrderBy(column, ascending);
        return jdbi.withHandle(h -> mapTo(h.createQuery(sql), type).list());
    }

    // ----- colonnes -----

    /**
     * Noms des colonnes de la table, dans l'ordre de la table.
     *
     * @return les noms tels que renvoyés par la base
     */
    public List<String> getColumns() {
        // WHERE 1 = 0 : on ne veut que les métadonnées, aucune ligne.
        return jdbi.withHandle(h -> h.createQuery("SELECT * FROM " + tableName + " WHERE 1 = 0")
                .scanResultSet((supplier, ctx) -> {
                    ResultSet rs = supplier.get();
                    ResultSetMetaData md = rs.getMetaData();
                    List<String> columns = new ArrayList<>(md.getColumnCount());
                    for (int i = 1; i <= md.getColumnCount(); i++) {
                        columns.add(md.getColumnLabel(i));
                    }
                    return columns;
                }));
    }

    /**
     * Nom de la table lue.
     *
     * @return le nom donné au constructeur
     */
    public String getTableName() {
        return tableName;
    }

    /**
     * Nom de la colonne clé primaire.
     *
     * @return le nom donné au constructeur, {@code id} par défaut
     */
    public String getIdColumn() {
        return idColumn;
    }

    // ---------------------------------------------------------------------

    /** Requête de toutes les lignes. */
    private String sqlAll() {
        return "SELECT * FROM " + tableName;
    }

    /** Requête d'une ligne par clé, paramètre nommé {@code :id}. */
    private String sqlById() {
        return "SELECT * FROM " + tableName + " WHERE " + idColumn + " = :id";
    }

    /** Requête de toutes les lignes triées ; la colonne est vérifiée contre la table. */
    private String sqlOrderBy(String column, boolean ascending) {
        return sqlAll() + " ORDER BY " + resolveColumn(column) + (ascending ? " ASC" : " DESC");
    }

    /** Types simples (String, Integer...) : mapping direct sur la 1re colonne. Sinon : bean via setters. */
    private static <T> ResultIterable<T> mapTo(Query q, Class<T> type) {
        if (type.isPrimitive() || type.getName().startsWith("java.")) {
            return q.mapTo(type);
        }
        return q.mapToBean(type);
    }

    /** Vérifie que la colonne existe dans la table (insensible à la casse) et renvoie son nom réel. */
    private String resolveColumn(String column) {
        if (column != null) {
            for (String c : getColumns()) {
                if (c.equalsIgnoreCase(column)) {
                    return c;
                }
            }
        }
        throw new IllegalArgumentException("Colonne inconnue dans " + tableName + " : " + column);
    }

    /** Renvoie {@code name} s'il est un identifiant SQL valide, sinon lève IllegalArgumentException ({@code what} sert au message). */
    private static String checkIdentifier(String name, String what) {
        if (name == null || !IDENTIFIER.matcher(name).matches()) {
            throw new IllegalArgumentException("Nom de " + what + " invalide : " + name);
        }
        return name;
    }
}
