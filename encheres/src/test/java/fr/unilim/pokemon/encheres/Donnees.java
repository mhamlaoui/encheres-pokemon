package fr.unilim.pokemon.encheres;

import fr.unilim.pokemon.encheres.modele.Enchere;
import fr.unilim.pokemon.encheres.modele.EtatPokemon;
import fr.unilim.pokemon.encheres.modele.Pokemon;
import fr.unilim.pokemon.encheres.modele.Stat;
import fr.unilim.pokemon.encheres.modele.StatutEnchere;

import java.time.OffsetDateTime;
import java.util.List;

/** Fabrique les objets utilisés par les tests. */
public class Donnees {

    public static Pokemon pikachu() {
        Pokemon p = new Pokemon();
        p.pokedexId = 25;
        p.nom = "Pikachu";
        p.description = "Une souris électrique.";
        p.types = List.of("electrik");
        p.stats = List.of(new Stat("pv", 35), new Stat("attaque", 55), new Stat("defense", 40),
                new Stat("attaque speciale", 50), new Stat("defense speciale", 50), new Stat("vitesse", 90));
        p.miseAPrix = 2000;
        p.valeurReelle = 2097;
        p.etat = EtatPokemon.EN_VENTE;
        return p;
    }

    /** Doit être appelée dans une transaction. */
    public static Enchere enchere(Pokemon pokemon, OffsetDateTime dateFin) {
        pokemon.persist();
        Enchere e = new Enchere();
        e.pokemon = pokemon;
        e.miseAPrix = pokemon.miseAPrix;
        e.dateFin = dateFin;
        e.statut = StatutEnchere.EN_COURS;
        e.persist();
        return e;
    }
}
