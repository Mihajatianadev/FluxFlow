package app.noyau;

import java.util.ArrayList;
import java.util.List;

/** Description d'une table : ses champs et ses liens. */
public final class Table {
    public final String nom;
    public final List<Champ> champs = new ArrayList<>();
    public final List<Lien> liens = new ArrayList<>();

    public Table(String nom) {
        this.nom = nom;
    }

    public Table champ(String nom, String type, boolean obligatoire, boolean unique, int taille) {
        champs.add(new Champ(nom, type, obligatoire, unique, taille, null, null));
        return this;
    }

    public Table choix(String nom, String cible, String libelle, boolean obligatoire) {
        champs.add(new Champ(nom, "choix", obligatoire, false, 0, cible, libelle));
        return this;
    }

    public Table lien(String cible, String libelle, String pivot, String moi, String autre) {
        liens.add(new Lien(cible, libelle, pivot, moi, autre));
        return this;
    }
}
