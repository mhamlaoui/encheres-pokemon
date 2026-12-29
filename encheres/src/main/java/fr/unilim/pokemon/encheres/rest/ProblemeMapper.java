package fr.unilim.pokemon.encheres.rest;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/** Transforme toute erreur HTTP (404, 400, 409...) en réponse JSON au format Probleme. */
@Provider
public class ProblemeMapper implements ExceptionMapper<WebApplicationException> {

    @Override
    public Response toResponse(WebApplicationException erreur) {
        Response.StatusType statut = erreur.getResponse().getStatusInfo();
        Probleme probleme = new Probleme(statut.getStatusCode(), statut.getReasonPhrase(), erreur.getMessage());
        return Response.status(statut)
                .type("application/problem+json")
                .entity(probleme)
                .build();
    }
}
