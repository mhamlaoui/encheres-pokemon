package fr.unilim.pokemon.encheres.modele;

import jakarta.persistence.Embeddable;

/** Une statistique de combat (attaque, vitesse...), stockée avec son Pokémon. */
@Embeddable
public class Stat {

    public String nom;
    public int valeur;

    public Stat() {
    }

    public Stat(String nom, int valeur) {
        this.nom = nom;
        this.valeur = valeur;
    }
}
