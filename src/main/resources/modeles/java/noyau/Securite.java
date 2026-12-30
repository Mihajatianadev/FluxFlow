package app.noyau;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.security.crypto.bcrypt.BCrypt;

/** Comptes, jeton des formulaires et limite des essais. */
public final class Securite {
    private static final Map<String, List<Long>> ESSAIS = new ConcurrentHashMap<>();

    private Securite() {
    }

    public static String nouveauJeton() {
        byte[] octets = new byte[32];
        new SecureRandom().nextBytes(octets);
        return HexFormat.of().formatHex(octets);
    }

    public static boolean jetonValide(Object attendu, String recu) {
        return attendu != null && recu != null
                && MessageDigest.isEqual(attendu.toString().getBytes(), recu.getBytes());
    }

    /** Cinq essais par minute et par clé. */
    public static boolean tropDEssais(String cle) {
        long maintenant = System.currentTimeMillis();
        List<Long> essais = ESSAIS.computeIfAbsent(cle, k -> new ArrayList<>());
        synchronized (essais) {
            essais.removeIf(t -> t < maintenant - 60_000);
            if (essais.size() >= 5) {
                return true;
            }
            essais.add(maintenant);
            return false;
        }
    }

    public static boolean connecter(String identifiant, String motDePasse) throws SQLException {
        try (Connection c = Db.ouvrir()) {
            List<Map<String, String>> comptes = Db.lire(c,
                    "SELECT mot_de_passe FROM devflow_utilisateur WHERE identifiant = ?", identifiant);
            return !comptes.isEmpty() && motDePasse != null
                    && BCrypt.checkpw(motDePasse, comptes.get(0).get("mot_de_passe"));
        }
    }

    /** @return les erreurs ; liste vide si le compte est créé. */
    public static List<String> inscrire(String identifiant, String motDePasse, String confirmation) throws SQLException {
        List<String> erreurs = new ArrayList<>();
        try (Connection c = Db.ouvrir()) {
            if (identifiant == null || !identifiant.matches("[A-Za-z0-9_.-]{3,50}")) {
                erreurs.add("Identifiant : 3 à 50 lettres, chiffres, point, - ou _.");
            } else if (!Db.lire(c, "SELECT id FROM devflow_utilisateur WHERE identifiant = ?", identifiant).isEmpty()) {
                erreurs.add("Cet identifiant est déjà pris.");
            }
            if (motDePasse == null || motDePasse.length() < 6 || motDePasse.length() > 72) {
                erreurs.add("Mot de passe : 6 à 72 caractères.");
            } else if (!motDePasse.equals(confirmation)) {
                erreurs.add("Les deux mots de passe sont différents.");
            }
            if (erreurs.isEmpty()) {
                Db.executer(c, "INSERT INTO devflow_utilisateur (identifiant, mot_de_passe) VALUES (?, ?)",
                        identifiant, BCrypt.hashpw(motDePasse, BCrypt.gensalt()));
            }
        }
        return erreurs;
    }
}
