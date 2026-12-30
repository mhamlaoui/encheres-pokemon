package fr.unilim.pokemon.encheres.rest;

import fr.unilim.pokemon.encheres.rest.dto.EnchereDTO;
import fr.unilim.pokemon.encheres.service.EnchereService;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

@Path("/pokemons")
@Produces(MediaType.APPLICATION_JSON)
public class PokemonResource {

    @Inject
    EnchereService service;

    @GET
    @Path("/{pokemonId}/encheres")
    public List<EnchereDTO> encheres(@PathParam("pokemonId") Long pokemonId) {
        return service.listerPourPokemon(pokemonId).stream().map(EnchereDTO::de).toList();
    }
}
