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

/** Un Pokémon du jeu. Deux Pikachu sont deux objets différents avec le même pokedexId. */
@Entity
public class Pokemon extends PanacheEntity {

    public int pokedexId;
    public String nom;

    @Column(length = 1000)
    public String description;

    public String imageUrl;

    @ElementCollection
    @OrderColumn
    public List<String> types = new ArrayList<>();

    @ElementCollection
    @OrderColumn
    public List<Stat> stats = new ArrayList<>();

    /** Prix de départ de sa dernière enchère. */
    public int miseAPrix;

    /** Secrète : ne doit apparaître dans aucun DTO. */
    public int valeurReelle;

    /** Null tant que le Pokémon n'appartient à aucun joueur. */
    public Long proprietaireId;

    @Enumerated(EnumType.STRING)
    public EtatPokemon etat;

    public OffsetDateTime finEntrainement;
}
