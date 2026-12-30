package app.noyau;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Liste, formulaire, enregistrement et suppression, communs à toutes les tables. */
public final class Crud {
    private static final int TAILLE_PAGE = 20;
    private final Table table;

    public Crud(Table table) {
        this.table = table;
    }

    public Map<String, Object> liste(int page) throws SQLException {
        try (Connection c = Db.ouvrir()) {
            int total = Integer.parseInt(Db.lire(c, "SELECT COUNT(*) AS n FROM " + Db.nom(table.nom)).get(0).get("n"));
            List<Map<String, String>> lignes = Db.lire(c, "SELECT * FROM " + Db.nom(table.nom) + " ORDER BY id DESC LIMIT "
                    + TAILLE_PAGE + " OFFSET " + (long) (Math.max(1, page) - 1) * TAILLE_PAGE);
            Map<String, Map<String, String>> choix = choix(c, false);
            // La liste montre le texte lié et « oui / non » plutôt que les valeurs enregistrées.
            for (Map<String, String> ligne : lignes) {
                for (Champ champ : table.champs) {
                    String v = ligne.get(champ.getNom());
                    if (champ.getType().equals("choix")) {
                        ligne.put(champ.getNom(), choix.get(champ.getNom()).getOrDefault(v, ""));
                    } else if (champ.getType().equals("booleen")) {
                        ligne.put(champ.getNom(), vrai(v) ? "oui" : "non");
                    }
                }
            }
            Map<String, Object> m = new HashMap<>();
            m.put("route", table.nom);
            m.put("champs", table.champs);
            m.put("lignes", lignes);
            m.put("page", Math.max(1, page));
            m.put("pages", (total + TAILLE_PAGE - 1) / TAILLE_PAGE);
            return m;
        }
    }

    /** @return null si la ligne demandée n'existe pas. */
    public Map<String, Object> formulaire(String id) throws SQLException {
        Map<String, String> valeurs = new HashMap<>();
        Map<String, Set<String>> coches = new HashMap<>();
        try (Connection c = Db.ouvrir()) {
            if (id != null) {
                List<Map<String, String>> lignes = Db.lire(c, "SELECT * FROM " + Db.nom(table.nom) + " WHERE id = ?", id);
                if (lignes.isEmpty()) {
                    return null;
                }
                valeurs.putAll(lignes.get(0));
                for (Champ champ : table.champs) {
                    String v = valeurs.get(champ.getNom());
                    if (champ.getType().equals("booleen")) {
                        valeurs.put(champ.getNom(), vrai(v) ? "1" : "0");
                    } else if (champ.getType().equals("dateheure") && v.length() >= 16) {
                        valeurs.put(champ.getNom(), v.substring(0, 16).replace(' ', 'T'));
                    }
                }
            }
            for (Lien lien : table.liens) {
                Set<String> ids = new LinkedHashSet<>();
                if (id != null) {
                    Db.lire(c, "SELECT " + Db.nom(lien.getAutre()) + " AS a FROM " + Db.nom(lien.getPivot()) + " WHERE "
                            + Db.nom(lien.getMoi()) + " = ?", id).forEach(l -> ids.add(l.get("a")));
                }
                coches.put(lien.getNom(), ids);
            }
            return modele(c, id, valeurs, coches, List.of());
        }
    }

    /**
     * @param saisie un paramètre de la requête d'après son nom (peut répondre null)
     * @param saisies toutes les valeurs d'un paramètre répété (peut répondre null)
     * @return null si tout est enregistré, sinon le formulaire à réafficher avec les erreurs.
     */
    public Map<String, Object> enregistrer(String id, Function<String, String> saisie,
            Function<String, String[]> saisies) throws SQLException {
        Map<String, String> valeurs = new HashMap<>();
        Map<String, Set<String>> coches = new HashMap<>();
        List<String> erreurs = new ArrayList<>();
        try (Connection c = Db.ouvrir()) {
            for (Champ champ : table.champs) {
                String v = saisie.apply(champ.getNom());
                v = v == null ? "" : v.trim();
                if (champ.getType().equals("booleen")) {
                    valeurs.put(champ.getNom(), v.equals("1") ? "1" : "0");
                    continue;
                }
                if (champ.getType().equals("decimal")) {
                    v = v.replace(',', '.');
                }
                valeurs.put(champ.getNom(), v);
                String erreur = erreur(champ, v);
                if (erreur == null && !v.isEmpty() && champ.isUnique() && !Db.lire(c, "SELECT id FROM " + Db.nom(table.nom)
                        + " WHERE " + Db.nom(champ.getNom()) + " = ? AND id <> ?", v, id == null ? "0" : id).isEmpty()) {
                    erreur = "cette valeur existe déjà.";
                }
                if (erreur != null) {
                    erreurs.add(champ.getNom() + " : " + erreur);
                }
            }
            for (Lien lien : table.liens) {
                Set<String> ids = new LinkedHashSet<>();
                String[] recus = saisies.apply(lien.getNom());
                for (String v : recus == null ? new String[0] : recus) {
                    if (v.matches("\\d{1,18}")) {
                        ids.add(v);
                    }
                }
                coches.put(lien.getNom(), ids);
            }
            if (!erreurs.isEmpty()) {
                return modele(c, id, valeurs, coches, erreurs);
            }
            try {
                c.setAutoCommit(false);
                ecrire(c, id, valeurs, coches);
                c.commit();
                return null;
            } catch (SQLException e) {
                c.rollback();
                c.setAutoCommit(true);
                System.err.println(e.getMessage());
                return modele(c, id, valeurs, coches, List.of("La base a refusé ces valeurs."));
            }
        }
    }

    private void ecrire(Connection c, String id, Map<String, String> valeurs, Map<String, Set<String>> coches)
            throws SQLException {
        List<String> colonnes = new ArrayList<>();
        List<Object> donnees = new ArrayList<>();
        for (Champ champ : table.champs) {
            String v = valeurs.get(champ.getNom());
            colonnes.add(Db.nom(champ.getNom()));
            if (v.isEmpty() && !champ.isObligatoire()) {
                donnees.add(null);
            } else {
                donnees.add(champ.getType().equals("dateheure") ? v.replace('T', ' ') : v);
            }
        }
        String cle = id;
        if (cle == null) {
            cle = Db.inserer(c, "INSERT INTO " + Db.nom(table.nom) + " (" + String.join(", ", colonnes) + ") VALUES ("
                    + String.join(", ", colonnes.stream().map(x -> "?").toList()) + ")", donnees.toArray());
        } else {
            donnees.add(cle);
            Db.executer(c, "UPDATE " + Db.nom(table.nom) + " SET "
                    + String.join(", ", colonnes.stream().map(x -> x + " = ?").toList()) + " WHERE id = ?",
                    donnees.toArray());
        }
        for (Lien lien : table.liens) {
            Db.executer(c, "DELETE FROM " + Db.nom(lien.getPivot()) + " WHERE " + Db.nom(lien.getMoi()) + " = ?", cle);
            for (String autre : coches.get(lien.getNom())) {
                Db.executer(c, "INSERT INTO " + Db.nom(lien.getPivot()) + " (" + Db.nom(lien.getMoi()) + ", "
                        + Db.nom(lien.getAutre()) + ") VALUES (?, ?)", cle, autre);
            }
        }
    }

    /** Faux si la base refuse, en général parce que la ligne est utilisée ailleurs. */
    public boolean supprimer(String id) throws SQLException {
        try (Connection c = Db.ouvrir()) {
            Db.executer(c, "DELETE FROM " + Db.nom(table.nom) + " WHERE id = ?", id);
            return true;
        } catch (SQLException e) {
            System.err.println(e.getMessage());
            return false;
        }
    }

    private Map<String, Object> modele(Connection c, String id, Map<String, String> valeurs,
            Map<String, Set<String>> coches, List<String> erreurs) throws SQLException {
        Map<String, Object> m = new HashMap<>();
        m.put("route", table.nom);
        m.put("champs", table.champs);
        m.put("liens", table.liens);
        m.put("choix", choix(c, true));
        m.put("id", id);
        m.put("valeurs", valeurs);
        m.put("coches", coches);
        m.put("erreurs", erreurs);
        return m;
    }

    private Map<String, Map<String, String>> choix(Connection c, boolean avecLiens) throws SQLException {
        Map<String, Map<String, String>> choix = new HashMap<>();
        for (Champ champ : table.champs) {
            if (champ.getType().equals("choix")) {
                choix.put(champ.getNom(), options(c, champ.getCible(), champ.getLibelle()));
            }
        }
        if (avecLiens) {
            for (Lien lien : table.liens) {
                choix.put(lien.getNom(), options(c, lien.getCible(), lien.getLibelle()));
            }
        }
        return choix;
    }

    private static Map<String, String> options(Connection c, String cible, String libelle) throws SQLException {
        Map<String, String> options = new LinkedHashMap<>();
        for (Map<String, String> l : Db.lire(c, "SELECT * FROM " + Db.nom(cible) + " ORDER BY "
                + (libelle.isEmpty() ? "id" : Db.nom(libelle)))) {
            options.put(l.get("id"), libelle.isEmpty() ? "#" + l.get("id") : l.get(libelle));
        }
        return options;
    }

    private static boolean vrai(String v) {
        return v.equals("1") || v.equals("t") || v.equals("true");
    }

    private static String erreur(Champ champ, String v) {
        if (v.isEmpty()) {
            return champ.isObligatoire() ? "ce champ est obligatoire." : null;
        }
        try {
            switch (champ.getType()) {
                case "entier" -> Integer.parseInt(v);
                case "decimal" -> new BigDecimal(v);
                case "choix" -> Long.parseLong(v);
                case "date" -> LocalDate.parse(v);
                case "dateheure" -> LocalDateTime.parse(v);
                case "texte" -> {
                    if (v.length() > champ.getTaille()) {
                        return champ.getTaille() + " caractères au plus.";
                    }
                }
                default -> {
                }
            }
            return null;
        } catch (NumberFormatException | DateTimeParseException e) {
            return "valeur invalide.";
        }
    }
}
