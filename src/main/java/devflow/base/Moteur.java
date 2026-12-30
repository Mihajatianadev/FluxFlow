package devflow.base;

public enum Moteur {
    MARIADB("MariaDB", "root"),
    POSTGRESQL("PostgreSQL", "postgres"),
    SQLITE("SQLite", "");

    public final String libelle;
    public final String utilisateurParDefaut;

    Moteur(String libelle, String utilisateurParDefaut) {
        this.libelle = libelle;
        this.utilisateurParDefaut = utilisateurParDefaut;
    }
}
