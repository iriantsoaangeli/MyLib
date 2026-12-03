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

    public CommonFetcher(DBConnect db, String tableName) {
        this(db, tableName, "id");
    }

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

    /** Toutes les lignes, en Map. */
    public List<Map<String, Object>> selectAll() {
        return jdbi.withHandle(h -> h.createQuery(sqlAll()).mapToMap().list());
    }

    /** Toutes les lignes, mappées sur {@code type}. */
    public <T> List<T> selectAll(Class<T> type) {
        return jdbi.withHandle(h -> mapTo(h.createQuery(sqlAll()), type).list());
    }

    // ----- select by id -----

    /** La ligne dont la clé vaut {@code id}, ou {@code null} si elle n'existe pas. */
    public Map<String, Object> selectById(Object id) {
        return jdbi.withHandle(h -> h.createQuery(sqlById()).bind("id", id).mapToMap().findOne().orElse(null));
    }

    /** La ligne dont la clé vaut {@code id}, mappée sur {@code type}, ou {@code null}. */
    public <T> T selectById(Object id, Class<T> type) {
        return jdbi.withHandle(h -> mapTo(h.createQuery(sqlById()).bind("id", id), type).findOne().orElse(null));
    }

    // ----- order by -----

    /** Toutes les lignes triées par {@code column}, croissant si {@code ascending}, sinon décroissant. */
    public List<Map<String, Object>> selectAllOrderBy(String column, boolean ascending) {
        String sql = sqlOrderBy(column, ascending);
        return jdbi.withHandle(h -> h.createQuery(sql).mapToMap().list());
    }

    /** Idem, ordre croissant. */
    public List<Map<String, Object>> selectAllOrderBy(String column) {
        return selectAllOrderBy(column, true);
    }

    /** Toutes les lignes triées par {@code column}, mappées sur {@code type}. */
    public <T> List<T> selectAllOrderBy(String column, boolean ascending, Class<T> type) {
        String sql = sqlOrderBy(column, ascending);
        return jdbi.withHandle(h -> mapTo(h.createQuery(sql), type).list());
    }

    // ----- colonnes -----

    /** Noms des colonnes de la table, dans l'ordre de la table (tels que renvoyés par la base). */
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

    public String getTableName() {
        return tableName;
    }

    public String getIdColumn() {
        return idColumn;
    }

    // ---------------------------------------------------------------------

    private String sqlAll() {
        return "SELECT * FROM " + tableName;
    }

    private String sqlById() {
        return "SELECT * FROM " + tableName + " WHERE " + idColumn + " = :id";
    }

    private String sqlOrderBy(String column, boolean ascending) {
        return sqlAll() + " ORDER BY " + resolveColumn(column) + (ascending ? " ASC" : " DESC");
    }

    // Types simples (String, Integer...) : mapping direct sur la 1re colonne. Sinon : bean via setters.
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

    private static String checkIdentifier(String name, String what) {
        if (name == null || !IDENTIFIER.matcher(name).matches()) {
            throw new IllegalArgumentException("Nom de " + what + " invalide : " + name);
        }
        return name;
    }
}
