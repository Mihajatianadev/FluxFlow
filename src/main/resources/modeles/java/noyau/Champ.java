package app.noyau;

/** Un champ de formulaire. Pour un choix, « cible » et « libelle » désignent la table liée. */
public final class Champ {
    private final String nom;
    private final String type;
    private final boolean obligatoire;
    private final boolean unique;
    private final int taille;
    private final String cible;
    private final String libelle;

    Champ(String nom, String type, boolean obligatoire, boolean unique, int taille, String cible, String libelle) {
        this.nom = nom;
        this.type = type;
        this.obligatoire = obligatoire;
        this.unique = unique;
        this.taille = taille;
        this.cible = cible;
        this.libelle = libelle;
    }

    public String getNom() {
        return nom;
    }

    public String getType() {
        return type;
    }

    public boolean isObligatoire() {
        return obligatoire;
    }

    public boolean isUnique() {
        return unique;
    }

    public int getTaille() {
        return taille;
    }

    public String getCible() {
        return cible;
    }

    public String getLibelle() {
        return libelle;
    }
}
