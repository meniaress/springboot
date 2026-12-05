package tn.esprit.autoloc.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.autoloc.domain.Equipement;
import tn.esprit.autoloc.domain.Maintenance;
import tn.esprit.autoloc.domain.Vehicule;
import tn.esprit.autoloc.dto.NbVehiculesAgenceDTO;
import tn.esprit.autoloc.dto.VehiculeRequestDTO;
import tn.esprit.autoloc.dto.VehiculeResponseDTO;
import tn.esprit.autoloc.dto.VehiculeResumeDTO;
import tn.esprit.autoloc.enums.CategorieVehicule;
import tn.esprit.autoloc.enums.StatutVehicule;
import tn.esprit.autoloc.service.IMaintenanceService;
import tn.esprit.autoloc.service.IVehiculeService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/vehicules")
@Tag(name = "Véhicules", description = "CRUD des véhicules, équipements et maintenances")
public class VehiculeController {

    private final IVehiculeService vehiculeService;
    private final IMaintenanceService maintenanceService;

    public VehiculeController(IVehiculeService vehiculeService, IMaintenanceService maintenanceService) {
        this.vehiculeService = vehiculeService;
        this.maintenanceService = maintenanceService;
    }

    @GetMapping
    @Operation(summary = "Lister les véhicules (format résumé)")
    @ApiResponse(responseCode = "200", description = "Liste au format résumé : id, immatriculation, marque, modèle")
    public List<VehiculeResumeDTO> findAll() {
        return vehiculeService.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lire un véhicule (attributs, nom de l'agence, libellés des équipements)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Véhicule trouvé"),
            @ApiResponse(responseCode = "404", description = "Véhicule introuvable")})
    public VehiculeResponseDTO findById(@PathVariable Long id) {
        return vehiculeService.findById(id);
    }

    @PostMapping
    @Operation(summary = "Créer un véhicule (données validées, statut DISPONIBLE)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Véhicule créé"),
            @ApiResponse(responseCode = "400", description = "Données invalides (une erreur par champ)"),
            @ApiResponse(responseCode = "404", description = "Agence introuvable"),
            @ApiResponse(responseCode = "409", description = "Immatriculation déjà utilisée")})
    public ResponseEntity<VehiculeResponseDTO> create(@Valid @RequestBody VehiculeRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vehiculeService.create(dto));
    }

    @PostMapping("/agences/{agenceId}")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer un véhicule avec ses équipements et l'affecter à une agence (enregistré par cascade PERSIST)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Véhicule créé, équipé et affecté"),
            @ApiResponse(responseCode = "404", description = "Agence ou équipement introuvable : rollback")})
    public Vehicule addVehiculeAndAssignToAgence(@PathVariable Long agenceId,
                                                 @RequestParam(required = false) List<Long> equipementIds,
                                                 @RequestBody Vehicule vehicule) {
        return vehiculeService.addVehiculeAndAssignToAgence(vehicule, agenceId, equipementIds);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier les attributs d'un véhicule")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Véhicule modifié"),
            @ApiResponse(responseCode = "404", description = "Véhicule introuvable")})
    public Vehicule update(@PathVariable Long id, @RequestBody Vehicule vehicule) {
        return vehiculeService.update(id, vehicule);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un véhicule sans historique")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Véhicule supprimé"),
            @ApiResponse(responseCode = "404", description = "Véhicule introuvable"),
            @ApiResponse(responseCode = "409", description = "Véhicule avec réservations ou maintenances")})
    public void delete(@PathVariable Long id) {
        vehiculeService.delete(id);
    }

    @GetMapping("/{id}/equipements")
    @Operation(summary = "Lister les équipements d'un véhicule")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Équipements du véhicule"),
            @ApiResponse(responseCode = "404", description = "Véhicule introuvable")})
    public List<Equipement> findEquipements(@PathVariable Long id) {
        return vehiculeService.findEquipements(id);
    }

    @PostMapping("/{id}/equipements/{equipementId}")
    @Operation(summary = "Affecter un équipement à un véhicule")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Équipement affecté (ligne ajoutée dans vehicule_equipement)"),
            @ApiResponse(responseCode = "404", description = "Véhicule ou équipement introuvable"),
            @ApiResponse(responseCode = "409", description = "Équipement déjà affecté à ce véhicule")})
    public Vehicule affecterEquipement(@PathVariable Long id, @PathVariable Long equipementId) {
        return vehiculeService.affecterEquipement(id, equipementId);
    }

    @DeleteMapping("/{id}/equipements/{equipementId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Retirer un équipement d'un véhicule (l'équipement est conservé)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Équipement retiré (ligne supprimée de vehicule_equipement)"),
            @ApiResponse(responseCode = "404", description = "Véhicule ou équipement introuvable"),
            @ApiResponse(responseCode = "409", description = "Équipement non affecté à ce véhicule")})
    public void desaffecterEquipement(@PathVariable Long id, @PathVariable Long equipementId) {
        vehiculeService.desaffecterEquipement(id, equipementId);
    }

    @PostMapping("/{id}/maintenances")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Planifier une maintenance pour un véhicule")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Maintenance planifiée"),
            @ApiResponse(responseCode = "404", description = "Véhicule introuvable"),
            @ApiResponse(responseCode = "409", description = "Dates incohérentes")})
    public Maintenance planifierMaintenance(@PathVariable Long id, @RequestBody Maintenance maintenance) {
        return maintenanceService.planifierMaintenance(id, maintenance);
    }

    // ---------- Étape 6 : recherches par Keywords (K1 à K10) ----------

    @GetMapping("/recherche/marque/{marque}")
    @Operation(summary = "K1 - Véhicules d'une marque")
    public List<VehiculeResumeDTO> findByMarque(@PathVariable String marque) {
        return vehiculeService.findByMarque(marque);
    }

    @GetMapping("/recherche/categorie/{categorie}/statut/{statut}")
    @Operation(summary = "K2 - Véhicules d'une catégorie et d'un statut")
    public List<VehiculeResumeDTO> findByCategorieAndStatut(@PathVariable CategorieVehicule categorie,
                                                            @PathVariable StatutVehicule statut) {
        return vehiculeService.findByCategorieAndStatut(categorie, statut);
    }

    @GetMapping("/recherche/tarif/{min}/{max}")
    @Operation(summary = "K3 - Tarif entre min et max, trié par tarif croissant")
    public List<VehiculeResumeDTO> findByTarifEntre(@PathVariable BigDecimal min, @PathVariable BigDecimal max) {
        return vehiculeService.findByTarifEntre(min, max);
    }

    @GetMapping("/recherche/modele/{motCle}")
    @Operation(summary = "K4 - Modèle contenant un mot-clé (sans tenir compte de la casse)")
    public List<VehiculeResumeDTO> findByModeleContenant(@PathVariable String motCle) {
        return vehiculeService.findByModeleContenant(motCle);
    }

    @GetMapping("/recherche/categories/{categories}")
    @Operation(summary = "K5 - Véhicules d'une liste de catégories (séparées par des virgules, ex. SUV,BERLINE)")
    public List<VehiculeResumeDTO> findByCategories(@PathVariable List<CategorieVehicule> categories) {
        return vehiculeService.findByCategories(categories);
    }

    @GetMapping("/recherche/existe/{immatriculation}")
    @Operation(summary = "K6 - Une immatriculation existe-t-elle déjà ?")
    public boolean existsByImmatriculation(@PathVariable String immatriculation) {
        return vehiculeService.existsByImmatriculation(immatriculation);
    }

    @GetMapping("/recherche/statut/{statut}/count")
    @Operation(summary = "K7 - Nombre de véhicules dans un statut")
    public long countByStatut(@PathVariable StatutVehicule statut) {
        return vehiculeService.countByStatut(statut);
    }

    @GetMapping("/recherche/moins-chers")
    @Operation(summary = "K8 - Les 3 véhicules les moins chers")
    public List<VehiculeResumeDTO> findLesMoinsChers() {
        return vehiculeService.findLesMoinsChers();
    }

    @GetMapping("/recherche/agence/{agenceId}")
    @Operation(summary = "K9 - Véhicules d'une agence")
    public List<VehiculeResumeDTO> findByAgence(@PathVariable Long agenceId) {
        return vehiculeService.findByAgence(agenceId);
    }

    @GetMapping("/recherche/sans-agence")
    @Operation(summary = "K10 - Véhicules sans agence")
    public List<VehiculeResumeDTO> findSansAgence() {
        return vehiculeService.findSansAgence();
    }

    // ---------- Étape 7 : recherches avec jointures JPQL (J1 à J8) ----------

    @GetMapping("/ville/{ville}")
    @Operation(summary = "J1 - Véhicules des agences d'une ville")
    public List<VehiculeResumeDTO> findByVilleAgence(@PathVariable String ville) {
        return vehiculeService.findByVilleAgence(ville);
    }

    @GetMapping("/equipement/{libelle}")
    @Operation(summary = "J2 - Véhicules possédant un équipement donné")
    public List<VehiculeResumeDTO> findByEquipement(@PathVariable String libelle) {
        return vehiculeService.findByEquipement(libelle);
    }

    @GetMapping("/equipements/au-moins/{n}")
    @Operation(summary = "J3 - Véhicules possédant au moins N équipements")
    public List<VehiculeResumeDTO> findAvecAuMoinsNEquipements(@PathVariable long n) {
        return vehiculeService.findAvecAuMoinsNEquipements(n);
    }

    @GetMapping("/reserves-par-client/{clientId}")
    @Operation(summary = "J4 - Véhicules déjà réservés par un client")
    public List<VehiculeResumeDTO> findReservesParClient(@PathVariable Long clientId) {
        return vehiculeService.findReservesParClient(clientId);
    }

    @GetMapping("/jamais-reserves")
    @Operation(summary = "J5 - Véhicules jamais réservés")
    public List<VehiculeResumeDTO> findJamaisReserves() {
        return vehiculeService.findJamaisReserves();
    }

    @GetMapping("/en-maintenance/{date}")
    @Operation(summary = "J6 - Véhicules en maintenance à une date (format AAAA-MM-JJ)")
    public List<VehiculeResumeDTO> findEnMaintenanceLe(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return vehiculeService.findEnMaintenanceLe(date);
    }

    @GetMapping("/nombre-par-agence")
    @Operation(summary = "J8 - Nombre de véhicules par agence")
    public List<NbVehiculesAgenceDTO> compterParAgence() {
        return vehiculeService.compterParAgence();
    }
}
