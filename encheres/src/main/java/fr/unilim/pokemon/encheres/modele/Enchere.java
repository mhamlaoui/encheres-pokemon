package fr.unilim.pokemon.encheres.modele;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * vente d'un pokémon, sans oublier qu'un pokémon peut être vendu aujourd'hui
 * demain après demain
 * bref il peut repasser plusieurs fois ici
 */
@Entity
public class Enchere extends PanacheEntity {

    @ManyToOne(optional = false)
    public Pokemon pokemon; // le fameux pokémon en vente

    /**
     * ID de la personne qui vend le pokémon, on s'en sert pour que la personne
     * qui a déposé le pokémon ne puisse pas enchérir dessus,
     * si c'est le système qui met le pokémon la valeur est NULL
     */
    public Long vendeurId;

    /**
     * copie du prix de depart pour cette enchère
     */
    public int miseAPrix;
    // date et heure de la fin de l'enchère
    public OffsetDateTime dateFin;
    // statut : EN_COURS, EN_ATTENTE_PAIEMENT, PAIEMENT_EN_COURS, PAYEE, SANS_PRENEUR
    @Enumerated(EnumType.STRING)
    public StatutEnchere statut;
    // id du gagnant, celui qui prends le pokémon a la fin, si personne NULL
    public Long gagnantId;
    // le prix que le gagnant doit payer pour le pokémon héhé rien n'est gratuit
    public Integer montantDu;
    // echeance avant mise en demeure & huissier de justice
    public OffsetDateTime echeancePaiement;

    /** les gens qui ont gagné mais qui ont pas payé */
    @ElementCollection
    public Set<Long> ecartes = new HashSet<>();
    // historique de la première mise ---> la dernière (ordre par id)
    @OneToMany(mappedBy = "enchere", cascade = CascadeType.ALL)
    @OrderBy("id")
    public List<Mise> mises = new ArrayList<>();

    /** Null au début, sinon la valeur misée la plus elevé */
    public Mise meilleureMise() {
        return mises.stream().max(Comparator.comparingInt(m -> m.montant)).orElse(null);
    }

    /**
     * fonction qui permet de renvoyer la meilleure mise de chaque enchérisseur
     * dans un ordre décroissant, sans ceux qui sont déjà dans ecartes,
     * sert à trier les acheteurs, si le premier ne peut pas payer, on prend le
     * deuxième etc.
     */
    public List<Mise> misesDesCandidats() {
        Set<Long> dejaVus = new HashSet<>(ecartes);
        return mises.stream()
                .sorted(Comparator.comparingInt((Mise m) -> m.montant).reversed())
                .filter(m -> dejaVus.add(m.utilisateurId))
                .toList();
    }

    /** la meilleure mise, ou la mise à prix si personne n'a encore misé. */
    public int prixActuel() {
        Mise meilleure = meilleureMise();
        return meilleure == null ? miseAPrix : meilleure.montant;
    }

    /**
     * appelée quand le gagnant abandonne ou que son délai de paiement est dépassé :
     * on le rajoute dans ecartes, on efface gagnant/montant/échéance
     * et on remet le statut à EN_COURS. Comme la date de fin est déjà passée,
     * la clôture suivante reprendra le premier candidat de misesDesCandidats().
     */
    public void ecarterGagnant() {
        ecartes.add(gagnantId);
        gagnantId = null;
        montantDu = null;
        echeancePaiement = null;
        statut = StatutEnchere.EN_COURS;
    }

    /** liste des enchères ouvertes */
    public static List<Enchere> enCours() {
        return list("statut = ?1 and dateFin > ?2 order by dateFin, id",
                StatutEnchere.EN_COURS, OffsetDateTime.now());
    }

    /**
     * ce que cloturer doit traiter
     */
    public static List<Enchere> aCloturer() {
        return list("statut = ?1 and dateFin <= ?2 order by dateFin, id",
                StatutEnchere.EN_COURS, OffsetDateTime.now());
    }

    /** gagnant en retard de paiement */
    public static List<Enchere> impayees() {
        return list("statut = ?1 and echeancePaiement <= ?2 order by id",
                StatutEnchere.EN_ATTENTE_PAIEMENT, OffsetDateTime.now());
    }
}
