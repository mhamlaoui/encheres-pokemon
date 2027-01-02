package fr.unilim.pokemon.encheres.modele;

import jakarta.persistence.Embeddable;

/** statistique du pokémon + constructeur */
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
