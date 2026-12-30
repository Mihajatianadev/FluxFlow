package app.noyau;

/** Relation plusieurs à plusieurs, par une table de liaison. */
public final class Lien {
    private final String nom;
    private final String cible;
    private final String libelle;
    private final String pivot;
    private final String moi;
    private final String autre;

    Lien(String cible, String libelle, String pivot, String moi, String autre) {
        this.nom = "liens_" + cible;
        this.cible = cible;
        this.libelle = libelle;
        this.pivot = pivot;
        this.moi = moi;
        this.autre = autre;
    }

    public String getNom() {
        return nom;
    }

    public String getCible() {
        return cible;
    }

    public String getLibelle() {
        return libelle;
    }

    public String getPivot() {
        return pivot;
    }

    public String getMoi() {
        return moi;
    }

    public String getAutre() {
        return autre;
    }
}
