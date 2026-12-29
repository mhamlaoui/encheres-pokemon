package fr.unilim.pokemon.encheres.client;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

@RegisterRestClient(configKey = "catalogue")
@Path("/pokemons")
public interface CatalogueClient {

    @GET
    @Path("/aleatoire")
    PokemonInfo tirerPokemon();
}
