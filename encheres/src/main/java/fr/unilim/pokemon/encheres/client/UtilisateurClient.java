package fr.unilim.pokemon.encheres.client;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

@RegisterRestClient(configKey = "utilisateurs")
@Path("/utilisateurs")
public interface UtilisateurClient {

    @GET
    @Path("/{utilisateurId}")
    UtilisateurInfo getUtilisateur(@PathParam("utilisateurId") Long utilisateurId);
}
