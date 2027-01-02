package fr.unilim.pokemon.encheres.rest;

import fr.unilim.pokemon.encheres.rest.dto.DemandeDTO;
import fr.unilim.pokemon.encheres.rest.dto.EnchereDTO;
import fr.unilim.pokemon.encheres.rest.dto.PokemonPossedeDTO;
import fr.unilim.pokemon.encheres.service.EnchereService;
import fr.unilim.pokemon.encheres.service.PokemonService;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

@Path("/pokemons")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PokemonResource {

    @Inject
    EnchereService encheres;

    @Inject
    PokemonService pokemons;

    @GET
    public List<PokemonPossedeDTO> collection(@QueryParam("proprietaireId") Long proprietaireId) {
        return pokemons.listerCollection(proprietaireId).stream().map(PokemonPossedeDTO::de).toList();
    }

    @GET
    @Path("/{pokemonId}/encheres")
    public List<EnchereDTO> encheres(@PathParam("pokemonId") Long pokemonId) {
        return encheres.listerPourPokemon(pokemonId).stream().map(EnchereDTO::de).toList();
    }

    @POST
    @Path("/{pokemonId}/vente")
    public void vendre(@PathParam("pokemonId") Long pokemonId, DemandeDTO demande) {
        pokemons.vendre(pokemonId, demande == null ? null : demande.utilisateurId());
    }
}
