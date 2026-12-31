package fr.unilim.pokemon.encheres.rest;

import fr.unilim.pokemon.encheres.rest.dto.DemandeDTO;
import fr.unilim.pokemon.encheres.rest.dto.EnchereDTO;
import fr.unilim.pokemon.encheres.rest.dto.MiseDTO;
import fr.unilim.pokemon.encheres.rest.dto.NouvelleMiseDTO;
import fr.unilim.pokemon.encheres.service.EnchereService;
import fr.unilim.pokemon.encheres.service.MiseService;
import fr.unilim.pokemon.encheres.service.PaiementService;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;

@Path("/encheres")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class EnchereResource {

    @Inject
    EnchereService service;

    @Inject
    MiseService mises;

    @Inject
    PaiementService paiements;

    @GET
    public List<EnchereDTO> lister(@QueryParam("type") String type,
                                   @QueryParam("prixMin") Integer prixMin,
                                   @QueryParam("prixMax") Integer prixMax) {
        return service.rechercher(type, prixMin, prixMax).stream().map(EnchereDTO::de).toList();
    }

    @GET
    @Path("/ventes")
    public List<EnchereDTO> topVentes(@QueryParam("limite") @DefaultValue("5") int limite) {
        return service.topVentes(limite).stream().map(EnchereDTO::de).toList();
    }

    @GET
    @Path("/gagnees")
    public List<EnchereDTO> gagnees(@QueryParam("utilisateurId") Long utilisateurId) {
        return service.listerGagnees(utilisateurId).stream().map(EnchereDTO::de).toList();
    }

    @GET
    @Path("/{enchereId}")
    public EnchereDTO detail(@PathParam("enchereId") Long enchereId) {
        return EnchereDTO.de(service.trouver(enchereId));
    }

    @GET
    @Path("/{enchereId}/mises")
    public List<MiseDTO> historique(@PathParam("enchereId") Long enchereId) {
        return service.trouver(enchereId).mises.stream().map(MiseDTO::de).toList();
    }

    @POST
    @Path("/{enchereId}/mises")
    public Response placerMise(@PathParam("enchereId") Long enchereId, NouvelleMiseDTO demande) {
        if (demande == null) {
            throw new BadRequestException("La mise est vide.");
        }
        MiseDTO creee = MiseDTO.de(mises.placer(enchereId, demande.utilisateurId(), demande.montant()));
        return Response.status(Response.Status.CREATED).entity(creee).build();
    }

    @POST
    @Path("/{enchereId}/paiement")
    public EnchereDTO payer(@PathParam("enchereId") Long enchereId, DemandeDTO demande) {
        return EnchereDTO.de(paiements.payer(enchereId, utilisateur(demande)));
    }

    @POST
    @Path("/{enchereId}/abandon")
    public void abandonner(@PathParam("enchereId") Long enchereId, DemandeDTO demande) {
        paiements.abandonner(enchereId, utilisateur(demande));
    }

    private Long utilisateur(DemandeDTO demande) {
        return demande == null ? null : demande.utilisateurId();
    }
}
