package fr.unilim.pokemon.encheres.service;

import fr.unilim.pokemon.encheres.client.PokemonInfo;
import fr.unilim.pokemon.encheres.modele.Enchere;
import fr.unilim.pokemon.encheres.modele.EtatPokemon;
import fr.unilim.pokemon.encheres.modele.Pokemon;
import fr.unilim.pokemon.encheres.modele.Stat;
import fr.unilim.pokemon.encheres.modele.StatutEnchere;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

/** Règles du jeu concernant les enchères. */
@ApplicationScoped
public class EnchereService {

    @ConfigProperty(name = "jeu.enchere.duree")
    Duration duree;

    public List<Enchere> listerEnCours() {
        return Enchere.enCours();
    }

    /** Un filtre null (ou un type vide) est ignoré. */
    public List<Enchere> rechercher(String type, Integer prixMin, Integer prixMax) {
        return listerEnCours().stream()
                .filter(e -> type == null || type.isBlank()
                        || e.pokemon.types.stream().anyMatch(t -> t.equalsIgnoreCase(type.trim())))
                .filter(e -> prixMin == null || e.prixActuel() >= prixMin)
                .filter(e -> prixMax == null || e.prixActuel() <= prixMax)
                .toList();
    }

    public Enchere trouver(Long enchereId) {
        Enchere enchere = Enchere.findById(enchereId);
        if (enchere == null) {
            throw new NotFoundException("L'enchère " + enchereId + " n'existe pas.");
        }
        return enchere;
    }

    /** Les enchères qu'un joueur a gagnées et dont le paiement n'est pas terminé, la plus urgente d'abord. */
    public List<Enchere> listerGagnees(Long utilisateurId) {
        if (utilisateurId == null) {
            throw new BadRequestException("Il faut préciser l'utilisateur.");
        }
        return Enchere.list("gagnantId = ?1 and statut in ?2 order by echeancePaiement, id", utilisateurId,
                List.of(StatutEnchere.EN_ATTENTE_PAIEMENT, StatutEnchere.PAIEMENT_EN_COURS));
    }

    /** Les enchères payées les plus chères depuis le début du jeu. À prix égal, la plus ancienne d'abord. */
    public List<Enchere> topVentes(int limite) {
        if (limite < 1) {
            throw new BadRequestException("La limite doit être d'au moins 1.");
        }
        return Enchere.find("statut = ?1 order by montantDu desc, id", StatutEnchere.PAYEE)
                .page(0, limite)
                .list();
    }

    /** Toutes les ventes d'un Pokémon, de la plus ancienne à la plus récente. */
    public List<Enchere> listerPourPokemon(Long pokemonId) {
        if (Pokemon.findById(pokemonId) == null) {
            throw new NotFoundException("Le Pokémon " + pokemonId + " n'existe pas.");
        }
        return Enchere.list("pokemon.id = ?1 order by id", pokemonId);
    }

    /** Crée un Pokémon et le met en vente au nom du système. */
    @Transactional
    public Enchere ouvrir(PokemonInfo info, int valeurReelle, int miseAPrix) {
        Pokemon pokemon = new Pokemon();
        pokemon.pokedexId = info.pokedexId();
        pokemon.nom = info.nom();
        pokemon.description = info.description();
        pokemon.imageUrl = info.imageUrl();
        pokemon.types.addAll(info.types());
        info.stats().forEach(s -> pokemon.stats.add(new Stat(s.nom(), s.valeur())));
        pokemon.valeurReelle = valeurReelle;
        pokemon.miseAPrix = miseAPrix;
        pokemon.etat = EtatPokemon.EN_VENTE;
        pokemon.persist();

        Enchere enchere = new Enchere();
        enchere.pokemon = pokemon;
        enchere.miseAPrix = miseAPrix;
        enchere.dateFin = OffsetDateTime.now().plus(duree);
        enchere.statut = StatutEnchere.EN_COURS;
        enchere.persist();
        return enchere;
    }
}
