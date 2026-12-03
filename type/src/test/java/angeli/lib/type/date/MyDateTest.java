package angeli.lib.type.date;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class MyDateTest {

    /** MyDate à une heure locale donnée (fuseau système), pour que les tests ne dépendent pas du fuseau. */
    private static MyDate at(String localDateTime) {
        Instant i = LocalDateTime.parse(localDateTime).atZone(ZoneId.systemDefault()).toInstant();
        return new MyDate(java.util.Date.from(i));
    }

    @Test
    void constructeurUtilDate() {
        java.util.Date d = new java.util.Date(1_700_000_000_123L);
        assertEquals(Instant.ofEpochMilli(1_700_000_000_123L), new MyDate(d).timestamp());
    }

    @Test
    void constructeurSqlDate() {
        java.sql.Date d = java.sql.Date.valueOf(LocalDate.of(2026, 12, 3));
        assertEquals(at("2026-12-03T00:00"), new MyDate(d));
    }

    @Test
    void constructeurNull() {
        assertThrows(NullPointerException.class, () -> new MyDate((java.util.Date) null));
        assertThrows(NullPointerException.class, () -> new MyDate((java.sql.Date) null));
    }

    @Test
    void day() {
        assertEquals(at("1970-01-01T00:00"), MyDate.day(0));
        assertEquals(at("2026-12-03T00:00"), MyDate.day(LocalDate.of(2026, 12, 3).toEpochDay()));
    }

    @Test
    void daysOfCalendaireEtStrict() {
        MyDate a = at("2026-12-01T23:00");
        MyDate b = at("2026-12-02T01:00");
        assertEquals(1, MyDate.daysOf(a, b));
        assertEquals(1, MyDate.daysOf(false, a, b));
        assertEquals(0, MyDate.daysOf(true, a, b));
        assertEquals(-1, MyDate.daysOf(b, a));
    }

    @Test
    void daysOfStrictPeriodes24h() {
        assertEquals(2, MyDate.daysOf(true, at("2026-12-01T10:00"), at("2026-12-03T11:00")));
        assertEquals(1, MyDate.daysOf(true, at("2026-12-01T10:00"), at("2026-12-03T09:00")));
    }

    @Test
    void daysOfTableauConsecutif() {
        MyDate a = at("2026-12-01T12:00");
        MyDate b = at("2026-12-04T12:00");
        MyDate c = at("2026-12-02T12:00");
        assertArrayEquals(new long[] {3, -2}, MyDate.daysOf(a, b, c));
        assertArrayEquals(new long[] {3, -2}, MyDate.daysOf(true, a, b, c));
        assertArrayEquals(new long[] {}, MyDate.daysOf(a));
        assertArrayEquals(new long[] {}, MyDate.daysOf());
    }

    @Test
    void comparable() {
        MyDate a = at("2026-12-01T12:00");
        MyDate b = at("2026-12-02T12:00");
        assertTrue(a.compareTo(b) < 0);
        assertTrue(b.compareTo(a) > 0);
        assertEquals(0, a.compareTo(at("2026-12-01T12:00")));
        assertEquals(java.util.List.of(a, b), java.util.stream.Stream.of(b, a).sorted().toList());
        assertThrows(NullPointerException.class, () -> a.compareTo(null));
    }

    @Test
    void immuableEtEgalite() {
        java.util.Date src = new java.util.Date(1_000L);
        MyDate d = new MyDate(src);
        src.setTime(2_000L);
        assertEquals(Instant.ofEpochMilli(1_000L), d.timestamp());
        assertEquals(new MyDate(new java.util.Date(1_000L)), d);
        assertEquals(new MyDate(new java.util.Date(1_000L)).hashCode(), d.hashCode());
    }
}
