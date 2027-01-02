package fr.unilim.pokemon.encheres.modele;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OrderColumn;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Dans cette classe on crée notre pokémon, on peut avoir deux pokémon de la
 * même espèce (même pokedexId) on initialise juste notre classe deux fois,
 * chacun aura son propre id
 */
@Entity
public class Pokemon extends PanacheEntity {

    public int pokedexId; // id dans le pokedex (numéro national entre 1 et 1025), différent de l'id de la
                          // base
    public String nom; // nom du pokémon

    @Column(length = 1000) // longueur modifiée à 1000, initialement 255
    public String description;

    public String imageUrl; // url pour récupérer l'image du pokemon (api)

    @ElementCollection
    @OrderColumn
    public List<String> types = new ArrayList<>(); // type élémentaire (exemple feu, eau, vol etc.) on crée une liste au
                                                   // pire vide jamais null

    @ElementCollection
    @OrderColumn
    public List<Stat> stats = new ArrayList<>(); // stat de notre pokémon, stat = nom + valeur (pv, attaque, déf etc.)
                                                 // sert à calculer la valeur réelle
    // prix de départ de la dernière enchère (l'enchère elle-même garde sa propre
    // copie)
    public int miseAPrix;
    // valeur estimée selon les stats (calculée par Estimation.valeurReelle), c'est
    // une valeur secrète :
    // qu'on ne fait pas sortir du dto sert à la revente au système, à
    // l'entraînement
    // et au calcul de la mise à prix (±40 %)
    public int valeurReelle;

    /**
     * initialisé à null au début : le pokémon n'appartient à personne (le vendeur
     * est le système),
     * si il appartient à quelqu'un cette variable prend l'id du proprio (pas le
     * nom, le nom est dans le service Utilisateurs),
     * rempli quand le gagnant paie l'enchère
     */
    public Long proprietaireId;

    @Enumerated(EnumType.STRING)
    public EtatPokemon etat; // EN_VENTE, DISPONIBLE, EN_ENTRAINEMENT, VENDU

    public OffsetDateTime finEntrainement; // date & heure de la fin de son entrainement
}
