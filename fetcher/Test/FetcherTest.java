import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import angeli.lib.fetcher.CommonFetcher;
import angeli.lib.fetcher.DBConnect;

/**
 * Test du jar sur la vraie base PostgreSQL gestion_hr, table departement (lecture seule).
 * 20 vérifications, note finale sur 20.
 *
 * Paramètres (variables d'environnement) : DB_URL, DB_USER, DB_PASSWORD.
 * Lancé par package.sh.
 */
public class FetcherTest {

    /** Bean pour tester le mapping vers une classe. */
    public static class Departement {
        private int id;
        private String code;
        private String label;
        private int nb;

        public int getId() { return id; }
        public void setId(int id) { this.id = id; }
        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
        public int getNb() { return nb; }
        public void setNb(int nb) { this.nb = nb; }
    }

    private interface Check {
        boolean run() throws Exception;
    }

    private static int passed = 0;
    private static int total = 0;

    private static void check(String name, Check c) {
        total++;
        boolean ok;
        String detail = "";
        try {
            ok = c.run();
        } catch (Exception e) {
            ok = false;
            detail = "  (" + e.getClass().getSimpleName() + " : " + e.getMessage() + ")";
        }
        if (ok) {
            passed++;
        }
        System.out.printf("  [%s] %2d. %s%s%n", ok ? " OK " : "FAIL", total, name, detail);
    }

    private interface Action {
        void run() throws Exception;
    }

    private static boolean throwsIAE(Action c) {
        try {
            c.run();
            return false;
        } catch (IllegalArgumentException e) {
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Liste d'une colonne lue en JDBC brut, pour comparer avec ce que renvoie la lib. */
    private static List<Object> rawColumn(DBConnect db, String sql) throws Exception {
        List<Object> values = new ArrayList<>();
        try (Connection c = db.getConnection(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                values.add(rs.getObject(1));
            }
        }
        return values;
    }

    private static List<Object> column(List<Map<String, Object>> rows, String col) {
        List<Object> values = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            values.add(r.get(col));
        }
        return values;
    }

    public static void main(String[] args) {
        String url = env("DB_URL", "jdbc:postgresql://localhost:5432/gestion_hr");
        String user = env("DB_USER", "postgres");
        String password = env("DB_PASSWORD", "postgres");

        DBConnect db = new DBConnect(url, user, password);
        CommonFetcher f = new CommonFetcher(db, "departement");

        System.out.println("Test sur " + url + " (table departement)");

        // --- DBConnect ---
        check("DBConnect.getConnection() ouvre une connexion valide", () -> {
            try (Connection c = db.getConnection()) {
                return c != null && c.isValid(2);
            }
        });
        check("La connexion est bien fermée après try-with-resources", () -> {
            Connection c;
            try (Connection tmp = db.getConnection()) {
                c = tmp;
            }
            return c.isClosed();
        });
        check("DBConnect.postgres(...) construit la bonne URL", () ->
                DBConnect.postgres("localhost", 5432, "gestion_hr", user, password).getUrl()
                        .equals("jdbc:postgresql://localhost:5432/gestion_hr"));

        // --- getColumns ---
        check("getColumns() = [id, code, label, nb]", () ->
                f.getColumns().equals(List.of("id", "code", "label", "nb")));

        // --- selectAll ---
        check("selectAll() n'est pas vide", () -> !f.selectAll().isEmpty());
        check("selectAll() a autant de lignes que COUNT(*)", () ->
                f.selectAll().size() == ((Number) rawColumn(db, "SELECT COUNT(*) FROM departement").get(0)).intValue());
        check("Chaque ligne a les 4 colonnes", () ->
                f.selectAll().stream().allMatch(r -> r.keySet().equals(new java.util.LinkedHashSet<>(f.getColumns()))));
        check("selectAll(Departement.class) a la même taille", () ->
                f.selectAll(Departement.class).size() == f.selectAll().size());
        check("selectAll(\"public.departement\") avec schéma fonctionne", () ->
                new CommonFetcher(db, "public.departement").selectAll().size() == f.selectAll().size());

        // --- selectById ---
        check("selectById(premier id) renvoie la bonne ligne", () -> {
            Object id = f.selectAll().get(0).get("id");
            return id.equals(f.selectById(id).get("id"));
        });
        check("selectById(-1) renvoie null", () -> f.selectById(-1) == null);
        check("selectById(id, Departement.class) mappe code et label", () -> {
            Map<String, Object> row = f.selectAll().get(0);
            Departement d = f.selectById(row.get("id"), Departement.class);
            return d != null && d.getCode().equals(row.get("code")) && d.getLabel().equals(row.get("label"));
        });
        check("selectById avec une autre colonne clé (code)", () -> {
            Map<String, Object> row = f.selectAll().get(0);
            Map<String, Object> byCode = new CommonFetcher(db, "departement", "code").selectById(row.get("code"));
            return byCode != null && byCode.get("id").equals(row.get("id"));
        });

        // --- order by ---
        check("selectAllOrderBy(\"id\", true) = ORDER BY id ASC", () ->
                column(f.selectAllOrderBy("id", true), "id").equals(rawColumn(db, "SELECT id FROM departement ORDER BY id ASC")));
        check("selectAllOrderBy(\"id\", false) = ORDER BY id DESC", () ->
                column(f.selectAllOrderBy("id", false), "id").equals(rawColumn(db, "SELECT id FROM departement ORDER BY id DESC")));
        check("selectAllOrderBy(\"label\") = ORDER BY label", () ->
                column(f.selectAllOrderBy("label"), "label").equals(rawColumn(db, "SELECT label FROM departement ORDER BY label")));
        check("selectAllOrderBy(\"LABEL\") marche sans tenir compte de la casse", () ->
                column(f.selectAllOrderBy("LABEL", true), "id").equals(column(f.selectAllOrderBy("label", true), "id")));
        check("selectAllOrderBy(\"code\", false, Departement.class) trié", () -> {
            List<Object> codes = new ArrayList<>();
            for (Departement d : f.selectAllOrderBy("code", false, Departement.class)) {
                codes.add(d.getCode());
            }
            return codes.equals(rawColumn(db, "SELECT code FROM departement ORDER BY code DESC"));
        });

        // --- sécurité ---
        check("Colonne inconnue dans ORDER BY refusée", () -> throwsIAE(() -> f.selectAllOrderBy("pas_une_colonne")));
        check("Injection SQL dans le nom de table refusée", () ->
                throwsIAE(() -> new CommonFetcher(db, "departement; DROP TABLE departement")));

        int note = Math.round(passed * 20f / total);
        System.out.println();
        System.out.println(passed + "/" + total + " vérifications réussies");
        System.out.println(note == 20 ? "RESULTAT : 20/20, le jar est bon." : "RESULTAT : " + note + "/20, le jar n'est PAS bon.");
        System.exit(note == 20 ? 0 : 1);
    }

    private static String env(String name, String def) {
        String v = System.getenv(name);
        return v == null || v.isEmpty() ? def : v;
    }
}
