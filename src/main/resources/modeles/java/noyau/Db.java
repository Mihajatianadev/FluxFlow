package app.noyau;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/** Accès JDBC. La connexion est décrite dans db.properties (ignoré par Git). */
public final class Db {
    private static final Properties CONFIG = new Properties();

    static {
        try (InputStream in = Db.class.getResourceAsStream("/db.properties")) {
            CONFIG.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            Class.forName(CONFIG.getProperty("pilote"));
        } catch (IOException | ClassNotFoundException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private Db() {
    }

    public static Connection ouvrir() throws SQLException {
        return DriverManager.getConnection(CONFIG.getProperty("url"), CONFIG.getProperty("utilisateur"),
                CONFIG.getProperty("motdepasse"));
    }

    private static boolean postgres() {
        return CONFIG.getProperty("url").startsWith("jdbc:postgresql");
    }

    /** Entoure un nom de table ou de colonne (les noms viennent du code, jamais du visiteur). */
    public static String nom(String nom) {
        return CONFIG.getProperty("url").startsWith("jdbc:mariadb") ? "`" + nom + "`" : "\"" + nom + "\"";
    }

    private static PreparedStatement preparer(Connection c, String sql, Object[] valeurs) throws SQLException {
        PreparedStatement p = c.prepareStatement(sql);
        for (int i = 0; i < valeurs.length; i++) {
            String v = valeurs[i] == null ? null : valeurs[i].toString();
            // PostgreSQL convertit lui-même un texte « sans type » vers le type de la colonne.
            if (postgres()) {
                if (v == null) {
                    p.setNull(i + 1, Types.OTHER);
                } else {
                    p.setObject(i + 1, v, Types.OTHER);
                }
            } else {
                p.setString(i + 1, v);
            }
        }
        return p;
    }

    public static List<Map<String, String>> lire(Connection c, String sql, Object... valeurs) throws SQLException {
        try (PreparedStatement p = preparer(c, sql, valeurs); ResultSet r = p.executeQuery()) {
            List<Map<String, String>> lignes = new ArrayList<>();
            while (r.next()) {
                Map<String, String> ligne = new LinkedHashMap<>();
                for (int i = 1; i <= r.getMetaData().getColumnCount(); i++) {
                    String v = r.getString(i);
                    ligne.put(r.getMetaData().getColumnLabel(i), v == null ? "" : v);
                }
                lignes.add(ligne);
            }
            return lignes;
        }
    }

    public static void executer(Connection c, String sql, Object... valeurs) throws SQLException {
        try (PreparedStatement p = preparer(c, sql, valeurs)) {
            p.executeUpdate();
        }
    }

    /** Ajoute une ligne et renvoie son « id ». */
    public static String inserer(Connection c, String sql, Object... valeurs) throws SQLException {
        if (postgres()) {
            return lire(c, sql + " RETURNING id", valeurs).get(0).get("id");
        }
        executer(c, sql, valeurs);
        String dernier = CONFIG.getProperty("url").startsWith("jdbc:sqlite") ? "last_insert_rowid()" : "LAST_INSERT_ID()";
        return lire(c, "SELECT " + dernier + " AS id").get(0).get("id");
    }
}
