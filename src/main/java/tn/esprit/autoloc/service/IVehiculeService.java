package tn.esprit.autoloc.service;

import tn.esprit.autoloc.domain.Equipement;
import tn.esprit.autoloc.domain.Vehicule;
import tn.esprit.autoloc.dto.NbVehiculesAgenceDTO;
import tn.esprit.autoloc.dto.VehiculeRequestDTO;
import tn.esprit.autoloc.dto.VehiculeResponseDTO;
import tn.esprit.autoloc.dto.VehiculeResumeDTO;
import tn.esprit.autoloc.enums.CategorieVehicule;
import tn.esprit.autoloc.enums.StatutVehicule;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface IVehiculeService {

    List<VehiculeResumeDTO> findAll();

    VehiculeResponseDTO findById(Long id);

    VehiculeResponseDTO create(VehiculeRequestDTO dto);

    Vehicule addVehiculeAndAssignToAgence(Vehicule vehicule, Long agenceId, List<Long> equipementIds);

    Vehicule update(Long id, Vehicule vehicule);

    void delete(Long id);

    Vehicule affecterEquipement(Long vehiculeId, Long equipementId);

    void desaffecterEquipement(Long vehiculeId, Long equipementId);

    List<Equipement> findEquipements(Long vehiculeId);

    // ---------- Keywords (K1 à K10) ----------

    List<VehiculeResumeDTO> findByMarque(String marque);

    List<VehiculeResumeDTO> findByCategorieAndStatut(CategorieVehicule categorie, StatutVehicule statut);

    List<VehiculeResumeDTO> findByTarifEntre(BigDecimal min, BigDecimal max);

    List<VehiculeResumeDTO> findByModeleContenant(String motCle);

    List<VehiculeResumeDTO> findByCategories(List<CategorieVehicule> categories);

    boolean existsByImmatriculation(String immatriculation);

    long countByStatut(StatutVehicule statut);

    List<VehiculeResumeDTO> findLesMoinsChers();

    List<VehiculeResumeDTO> findByAgence(Long agenceId);

    List<VehiculeResumeDTO> findSansAgence();

    // ---------- Jointures (J1 à J8) ----------

    List<VehiculeResumeDTO> findByVilleAgence(String ville);

    List<VehiculeResumeDTO> findByEquipement(String libelle);

    List<VehiculeResumeDTO> findAvecAuMoinsNEquipements(long n);

    List<VehiculeResumeDTO> findReservesParClient(Long clientId);

    List<VehiculeResumeDTO> findJamaisReserves();

    List<VehiculeResumeDTO> findEnMaintenanceLe(LocalDate date);

    List<NbVehiculesAgenceDTO> compterParAgence();
}
