package angeli.lib.type.date;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Date uniforme de angeli.lib : un instant précis, immuable, comparable (ordre chronologique).
 * <p>
 * Le fuseau utilisé pour passer d'un instant à un jour est celui du système
 * ({@link ZoneId#systemDefault()}), lu à chaque appel.
 *
 * <pre>
 * MyDate a = new MyDate(resultSet.getDate("debut"));   // java.sql.Date
 * MyDate b = new MyDate(new java.util.Date());
 * long n = MyDate.daysOf(a, b);                         // jours calendaires
 * long m = MyDate.daysOf(true, a, b);                   // périodes de 24 h complètes
 * MyDate jour0 = MyDate.day(0);                         // 1970-01-01 à minuit
 * </pre>
 */
public final class MyDate implements Comparable<MyDate> {

    /** L'instant représenté, jamais {@code null}. */
    private final Instant t;

    /**
     * Construit depuis une {@link java.util.Date}, ou une de ses sous-classes
     * ({@link java.sql.Date}, {@link java.sql.Timestamp}).
     * Précision : la milliseconde (les nanosecondes d'un Timestamp sont perdues).
     * La date reçue est copiée : la modifier ensuite ne change pas cette MyDate.
     *
     * @param date la date source
     * @throws NullPointerException si {@code date} est {@code null}
     */
    public MyDate(java.util.Date date) {
        // getTime() et non toInstant() : java.sql.Date.toInstant() lève UnsupportedOperationException.
        this(Instant.ofEpochMilli(Objects.requireNonNull(date, "date").getTime()));
    }

    /**
     * Construit depuis une {@link java.sql.Date} (ex. {@code resultSet.getDate(...)}) :
     * minuit du jour indiqué, dans le fuseau système.
     *
     * @param date la date source
     * @throws NullPointerException si {@code date} est {@code null}
     */
    public MyDate(java.sql.Date date) {
        this((java.util.Date) date);
    }

    /**
     * Construit directement depuis un instant (usage interne).
     *
     * @param t l'instant, non {@code null}
     */
    private MyDate(Instant t) {
        this.t = t;
    }

    /**
     * Renvoie l'instant représenté.
     *
     * @return l'instant, jamais {@code null}
     */
    public Instant timestamp() {
        return t;
    }

    /**
     * Renvoie le jour {@code n} compté depuis le 1970-01-01, à minuit dans le fuseau système.
     * {@code day(0)} est le 1970-01-01, {@code day(-1)} le 1969-12-31.
     *
     * @param n numéro du jour depuis le 1970-01-01
     * @return la date de ce jour à minuit
     */
    public static MyDate day(long n) {
        return new MyDate(LocalDate.ofEpochDay(n).atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    /**
     * Nombre de jours de {@code from} à {@code to}, en jours calendaires (non strict, heure ignorée).
     * Équivaut à {@code daysOf(false, from, to)}.
     *
     * @param from date de départ
     * @param to   date d'arrivée
     * @return le nombre de jours, négatif si {@code to} est avant {@code from}
     * @throws NullPointerException si une des dates est {@code null}
     */
    public static long daysOf(MyDate from, MyDate to) {
        return daysOf(false, from, to);
    }

    /**
     * Nombre de jours de {@code from} à {@code to}.
     * Exemple, du 1er à 23 h au 2 à 1 h : 0 en strict, 1 sinon.
     *
     * @param strict {@code true} : nombre de périodes de 24 h complètes entre les deux instants ;
     *               {@code false} : différence en jours calendaires dans le fuseau système, heure ignorée
     * @param from   date de départ
     * @param to     date d'arrivée
     * @return le nombre de jours, négatif si {@code to} est avant {@code from}
     * @throws NullPointerException si une des dates est {@code null}
     */
    public static long daysOf(boolean strict, MyDate from, MyDate to) {
        if (strict) {
            return ChronoUnit.DAYS.between(from.timestamp(), to.timestamp());
        }
        return ChronoUnit.DAYS.between(from.localDate(), to.localDate());
    }

    /**
     * Différences consécutives en jours calendaires (non strict) : [d0→d1, d1→d2, ...].
     * Équivaut à {@code daysOf(false, dates)}.
     *
     * @param dates les dates, dans l'ordre voulu
     * @return n-1 valeurs pour n dates ; tableau vide pour 0 ou 1 date
     * @throws NullPointerException si le tableau ou une des dates est {@code null}
     */
    public static long[] daysOf(MyDate... dates) {
        return daysOf(false, dates);
    }

    /**
     * Différences consécutives : [d0→d1, d1→d2, ...].
     * Chaque valeur est calculée comme {@link #daysOf(boolean, MyDate, MyDate)}.
     *
     * @param strict {@code true} : périodes de 24 h complètes ; {@code false} : jours calendaires
     * @param dates  les dates, dans l'ordre voulu
     * @return n-1 valeurs pour n dates ; tableau vide pour 0 ou 1 date
     * @throws NullPointerException si le tableau ou une des dates est {@code null}
     */
    public static long[] daysOf(boolean strict, MyDate... dates) {
        long[] out = new long[Math.max(0, dates.length - 1)];
        for (int i = 0; i < out.length; i++) {
            out[i] = daysOf(strict, dates[i], dates[i + 1]);
        }
        return out;
    }

    /**
     * Le jour de cet instant dans le fuseau système.
     *
     * @return le jour, sans heure
     */
    private LocalDate localDate() {
        return LocalDate.ofInstant(timestamp(), ZoneId.systemDefault());
    }

    /**
     * Ordre chronologique : la date la plus ancienne vient en premier.
     * Cohérent avec {@link #equals(Object)} : 0 si et seulement si les deux dates sont égales.
     *
     * @param other la date à comparer
     * @return négatif si cette date est avant {@code other}, 0 si au même instant, positif si après
     * @throws NullPointerException si {@code other} est {@code null}
     */
    @Override
    public int compareTo(MyDate other) {
        return timestamp().compareTo(other.timestamp());
    }

    /**
     * Deux MyDate sont égales si elles représentent le même instant.
     *
     * @param o l'objet à comparer
     * @return {@code true} si {@code o} est une MyDate au même instant
     */
    @Override
    public boolean equals(Object o) {
        return o instanceof MyDate other && timestamp().equals(other.timestamp());
    }

    /**
     * Code de hachage cohérent avec {@link #equals(Object)}.
     *
     * @return le hash de l'instant
     */
    @Override
    public int hashCode() {
        return timestamp().hashCode();
    }

    /**
     * L'instant au format ISO-8601 en UTC, ex. {@code 2026-12-03T10:15:30Z}.
     *
     * @return le texte de l'instant
     */
    @Override
    public String toString() {
        return timestamp().toString();
    }
}
