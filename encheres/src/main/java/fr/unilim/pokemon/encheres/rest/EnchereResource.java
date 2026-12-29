package fr.unilim.pokemon.encheres.rest;

import fr.unilim.pokemon.encheres.rest.dto.EnchereDTO;
import fr.unilim.pokemon.encheres.service.EnchereService;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

@Path("/encheres")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class EnchereResource {

    @Inject
    EnchereService service;

    @GET
    public List<EnchereDTO> lister() {
        return service.listerEnCours().stream().map(EnchereDTO::de).toList();
    }

    @GET
    @Path("/{enchereId}")
    public EnchereDTO detail(@PathParam("enchereId") Long enchereId) {
        return EnchereDTO.de(service.trouver(enchereId));
    }
}
