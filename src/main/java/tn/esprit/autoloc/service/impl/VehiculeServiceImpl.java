package tn.esprit.autoloc.service.impl;

import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.domain.Agence;
import tn.esprit.autoloc.domain.Equipement;
import tn.esprit.autoloc.domain.Vehicule;
import tn.esprit.autoloc.dto.NbVehiculesAgenceDTO;
import tn.esprit.autoloc.dto.VehiculeRequestDTO;
import tn.esprit.autoloc.dto.VehiculeResponseDTO;
import tn.esprit.autoloc.dto.VehiculeResumeDTO;
import tn.esprit.autoloc.enums.CategorieVehicule;
import tn.esprit.autoloc.enums.StatutVehicule;
import tn.esprit.autoloc.exception.BusinessRuleException;
import tn.esprit.autoloc.exception.ResourceNotFoundException;
import tn.esprit.autoloc.repository.IAgenceRepository;
import tn.esprit.autoloc.repository.IEquipementRepository;
import tn.esprit.autoloc.repository.IReservationRepository;
import tn.esprit.autoloc.repository.IVehiculeRepository;
import tn.esprit.autoloc.service.IVehiculeService;
import tn.esprit.autoloc.web.mapper.VehiculeMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class VehiculeServiceImpl implements IVehiculeService {

    private final IVehiculeRepository vehiculeRepository;
    private final IEquipementRepository equipementRepository;
    private final IReservationRepository reservationRepository;
    private final IAgenceRepository agenceRepository;
    private final VehiculeMapper vehiculeMapper;

    public VehiculeServiceImpl(IVehiculeRepository vehiculeRepository,
                               IEquipementRepository equipementRepository,
                               IReservationRepository reservationRepository,
                               IAgenceRepository agenceRepository,
                               VehiculeMapper vehiculeMapper) {
        this.vehiculeRepository = vehiculeRepository;
        this.equipementRepository = equipementRepository;
        this.reservationRepository = reservationRepository;
        this.agenceRepository = agenceRepository;
        this.vehiculeMapper = vehiculeMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehiculeResumeDTO> findAll() {
        return resumes(vehiculeRepository.findAll());
    }

    /**
     * Requête J7 : véhicule, agence et équipements chargés en une seule requête SQL.
     * La conversion en DTO se fait ici, dans la transaction (associations LAZY).
     */
    @Override
    @Transactional(readOnly = true)
    public VehiculeResponseDTO findById(Long id) {
        Vehicule vehicule = vehiculeRepository.findByIdAvecEquipements(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicule", id));
        return vehiculeMapper.toDto(vehicule);
    }

    /**
     * L'agence est résolue par le service (404 si absente), puis associée par la méthode de
     * synchronisation Agence.addVehicule. K6 : une immatriculation déjà utilisée est refusée (409).
     */
    @Override
    @Transactional
    public VehiculeResponseDTO create(VehiculeRequestDTO dto) {
        Agence agence = agenceRepository.findById(dto.agenceId())
                .orElseThrow(() -> new ResourceNotFoundException("Agence", dto.agenceId()));
        if (vehiculeRepository.existsByImmatriculation(dto.immatriculation())) {
            throw new BusinessRuleException("L'immatriculation " + dto.immatriculation() + " est déjà utilisée");
        }
        Vehicule vehicule = vehiculeMapper.toEntity(dto);
        agence.addVehicule(vehicule);
        return vehiculeMapper.toDto(vehiculeRepository.save(vehicule));
    }

    /**
     * Aucun save : INSERT du véhicule envoyé au commit par cascade PERSIST depuis l'agence,
     * suivi des lignes vehicule_equipement (équipements existants, sans cascade).
     */
    @Override
    @Transactional
    public Vehicule addVehiculeAndAssignToAgence(Vehicule vehicule, Long agenceId, List<Long> equipementIds) {
        Agence agence = agenceRepository.findById(agenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Agence", agenceId));
        vehicule.setIdVehicule(null);
        if (equipementIds != null) {
            equipementIds.stream().distinct().map(this::getEquipement).forEach(vehicule::addEquipement);
        }
        agence.addVehicule(vehicule);
        return vehicule;
    }

    @Override
    @Transactional
    public Vehicule update(Long id, Vehicule vehicule) {
        Vehicule existant = getVehicule(id);
        existant.setImmatriculation(vehicule.getImmatriculation());
        existant.setMarque(vehicule.getMarque());
        existant.setModele(vehicule.getModele());
        existant.setCategorie(vehicule.getCategorie());
        existant.setTarifJournalier(vehicule.getTarifJournalier());
        existant.setStatut(vehicule.getStatut());
        return chargerAssociations(existant);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Vehicule vehicule = getVehicule(id);
        if (reservationRepository.existsByVehiculeIdVehicule(id) || !vehicule.getMaintenances().isEmpty()) {
            throw new BusinessRuleException(
                    "Le véhicule " + id + " possède un historique (réservations / maintenances) : suppression refusée");
        }
        if (vehicule.getAgence() != null) {
            vehicule.getAgence().removeVehicule(vehicule);
        }
        new ArrayList<>(vehicule.getEquipements()).forEach(vehicule::removeEquipement);
        vehiculeRepository.delete(vehicule);
    }

    /** Ajoute une ligne dans vehicule_equipement (côté propriétaire). */
    @Override
    @Transactional
    public Vehicule affecterEquipement(Long vehiculeId, Long equipementId) {
        Vehicule vehicule = getVehicule(vehiculeId);
        Equipement equipement = getEquipement(equipementId);
        if (vehicule.getEquipements().contains(equipement)) {
            throw new BusinessRuleException(
                    "L'équipement " + equipementId + " est déjà affecté au véhicule " + vehiculeId);
        }
        vehicule.addEquipement(equipement);
        return chargerAssociations(vehicule);
    }

    /** Supprime la ligne de vehicule_equipement ; l'équipement est conservé. */
    @Override
    @Transactional
    public void desaffecterEquipement(Long vehiculeId, Long equipementId) {
        Vehicule vehicule = getVehicule(vehiculeId);
        Equipement equipement = getEquipement(equipementId);
        if (!vehicule.getEquipements().contains(equipement)) {
            throw new BusinessRuleException(
                    "L'équipement " + equipementId + " n'est pas affecté au véhicule " + vehiculeId);
        }
        vehicule.removeEquipement(equipement);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Equipement> findEquipements(Long vehiculeId) {
        return List.copyOf(getVehicule(vehiculeId).getEquipements());
    }

    // ---------- Keywords (K1 à K10) ----------

    @Override
    @Transactional(readOnly = true)
    public List<VehiculeResumeDTO> findByMarque(String marque) {
        return resumes(vehiculeRepository.findByMarque(marque));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehiculeResumeDTO> findByCategorieAndStatut(CategorieVehicule categorie, StatutVehicule statut) {
        return resumes(vehiculeRepository.findByCategorieAndStatut(categorie, statut));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehiculeResumeDTO> findByTarifEntre(BigDecimal min, BigDecimal max) {
        return resumes(vehiculeRepository.findByTarifJournalierBetweenOrderByTarifJournalierAsc(min, max));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehiculeResumeDTO> findByModeleContenant(String motCle) {
        return resumes(vehiculeRepository.findByModeleContainingIgnoreCase(motCle));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehiculeResumeDTO> findByCategories(List<CategorieVehicule> categories) {
        return resumes(vehiculeRepository.findByCategorieIn(categories));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByImmatriculation(String immatriculation) {
        return vehiculeRepository.existsByImmatriculation(immatriculation);
    }

    @Override
    @Transactional(readOnly = true)
    public long countByStatut(StatutVehicule statut) {
        return vehiculeRepository.countByStatut(statut);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehiculeResumeDTO> findLesMoinsChers() {
        return resumes(vehiculeRepository.findTop3ByOrderByTarifJournalierAsc());
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehiculeResumeDTO> findByAgence(Long agenceId) {
        return resumes(vehiculeRepository.findByAgenceIdAgence(agenceId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehiculeResumeDTO> findSansAgence() {
        return resumes(vehiculeRepository.findByAgenceIsNull());
    }

    // ---------- Jointures (J1 à J8) ----------

    @Override
    @Transactional(readOnly = true)
    public List<VehiculeResumeDTO> findByVilleAgence(String ville) {
        return resumes(vehiculeRepository.findByVilleAgence(ville));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehiculeResumeDTO> findByEquipement(String libelle) {
        return resumes(vehiculeRepository.findByEquipement(libelle));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehiculeResumeDTO> findAvecAuMoinsNEquipements(long n) {
        return resumes(vehiculeRepository.findAvecAuMoinsNEquipements(n));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehiculeResumeDTO> findReservesParClient(Long clientId) {
        return resumes(vehiculeRepository.findReservesParClient(clientId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehiculeResumeDTO> findJamaisReserves() {
        return resumes(vehiculeRepository.findJamaisReserves());
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehiculeResumeDTO> findEnMaintenanceLe(LocalDate date) {
        return resumes(vehiculeRepository.findEnMaintenanceLe(date));
    }

    @Override
    @Transactional(readOnly = true)
    public List<NbVehiculesAgenceDTO> compterParAgence() {
        return vehiculeRepository.compterParAgence();
    }

    // ---------- Utilitaires ----------

    private List<VehiculeResumeDTO> resumes(List<Vehicule> vehicules) {
        return vehiculeMapper.toResumeDtoList(vehicules);
    }

    private Vehicule getVehicule(Long id) {
        return vehiculeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicule", id));
    }

    private Equipement getEquipement(Long id) {
        return equipementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Equipement", id));
    }

    private static Vehicule chargerAssociations(Vehicule vehicule) {
        Hibernate.initialize(vehicule.getAgence());
        Hibernate.initialize(vehicule.getEquipements());
        Hibernate.initialize(vehicule.getMaintenances());
        return vehicule;
    }
}
