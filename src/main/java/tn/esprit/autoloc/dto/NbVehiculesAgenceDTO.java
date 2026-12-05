package tn.esprit.autoloc.dto;

/** Résultat de la requête J8 : nombre de véhicules par agence. */
public record NbVehiculesAgenceDTO(String agenceNom, Long nbVehicules) {
}
