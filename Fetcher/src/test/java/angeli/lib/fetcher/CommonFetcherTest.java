package angeli.lib.fetcher;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CommonFetcherTest {

    // DB_CLOSE_DELAY=-1 : la base en mémoire survit entre deux connexions.
    private static final DBConnect DB = new DBConnect("jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1", "sa", "");
    private static CommonFetcher fetcher;

    public static class Client {
        private int id;
        private String nom;
        private int age;

        public int getId() { return id; }
        public void setId(int id) { this.id = id; }
        public String getNom() { return nom; }
        public void setNom(String nom) { this.nom = nom; }
        public int getAge() { return age; }
        public void setAge(int age) { this.age = age; }
    }

    @BeforeAll
    static void setUp() throws Exception {
        try (Connection c = DB.getConnection(); Statement st = c.createStatement()) {
            st.execute("CREATE TABLE client (id INT PRIMARY KEY, nom VARCHAR(50), age INT)");
            st.execute("INSERT INTO client VALUES (1, 'Rakoto', 30), (2, 'Andry', 25), (3, 'Zo', 40)");
        }
        fetcher = new CommonFetcher(DB, "client");
    }

    @Test
    void selectAll() {
        assertEquals(3, fetcher.selectAll().size());
        assertEquals(3, fetcher.selectAll(Client.class).size());
    }

    @Test
    void selectById() {
        Map<String, Object> row = fetcher.selectById(2);
        assertEquals("Andry", row.get("nom"));
        assertNull(fetcher.selectById(99));

        Client c = fetcher.selectById(3, Client.class);
        assertEquals("Zo", c.getNom());
        assertEquals(40, c.getAge());
        assertNull(fetcher.selectById(99, Client.class));
    }

    @Test
    void selectAllOrderBy() {
        List<Map<String, Object>> asc = fetcher.selectAllOrderBy("age", true);
        assertEquals(25, asc.get(0).get("age"));
        List<Client> desc = fetcher.selectAllOrderBy("nom", false, Client.class);
        assertEquals("Zo", desc.get(0).getNom());
    }

    @Test
    void getColumns() {
        assertEquals(List.of("ID", "NOM", "AGE"), fetcher.getColumns());
    }

    @Test
    void rejetteLesNomsDangereux() {
        assertThrows(IllegalArgumentException.class, () -> new CommonFetcher(DB, "client; DROP TABLE client"));
        assertThrows(IllegalArgumentException.class, () -> fetcher.selectAllOrderBy("age; DROP TABLE client", true));
    }
}
