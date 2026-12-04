package tn.esprit.ms5.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import tn.esprit.ms5.config.security.CurrentUser;
import tn.esprit.ms5.dto.permission.SharingPermissionRequest;
import tn.esprit.ms5.dto.permission.SharingPermissionResponse;
import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.entity.SharingPermission;
import tn.esprit.ms5.entity.enums.DataCategory;
import tn.esprit.ms5.exception.ConflictException;
import tn.esprit.ms5.exception.ResourceNotFoundException;
import tn.esprit.ms5.mapper.SharingPermissionMapper;
import tn.esprit.ms5.repository.ContactRepository;
import tn.esprit.ms5.repository.SharingPermissionRepository;

/**
 * Octroi et revocation des permissions de partage, par contact et par categorie.
 * Un contact n'a AUCUN droit par defaut : seule une ligne granted = true autorise le partage.
 * Tout changement d'etat passe par ConsentRecorder (historique ecrit dans la meme transaction).
 */
@Service
public class SharingPermissionService {

    private final ContactRepository contactRepository;
    private final SharingPermissionRepository permissionRepository;
    private final ConsentRecorder consentRecorder;
    private final SharingPermissionMapper permissionMapper;
    private final RetireeGuard retireeGuard;
    private final Clock clock;

    public SharingPermissionService(ContactRepository contactRepository,
                                    SharingPermissionRepository permissionRepository,
                                    ConsentRecorder consentRecorder,
                                    SharingPermissionMapper permissionMapper,
                                    RetireeGuard retireeGuard,
                                    Clock clock) {
        this.contactRepository = contactRepository;
        this.permissionRepository = permissionRepository;
        this.consentRecorder = consentRecorder;
        this.permissionMapper = permissionMapper;
        this.retireeGuard = retireeGuard;
        this.clock = clock;
    }

    /** Permissions existantes du contact. Une categorie sans ligne equivaut a "non accordee". */
    @Transactional(readOnly = true)
    public List<SharingPermissionResponse> list(Long contactId) {
        CurrentUser owner = retireeGuard.requireRetiree();
        Contact contact = findOwnedContact(contactId, owner.userId());
        return permissionRepository.findByContactId(contact.getId()).stream()
                .map(permissionMapper::toResponse)
                .toList();
    }

    /**
     * Accorde ou revoque la permission d'une categorie selon request.granted().
     * Aucun changement d'etat (deja accordee, deja revoquee ou inexistante) : aucune ecriture,
     * aucun historique. Une revocation sans ligne existante renvoie une reponse "non accordee"
     * sans id (aucune ligne n'est creee).
     */
    @Transactional
    public SharingPermissionResponse setPermission(Long contactId, DataCategory category,
                                                   SharingPermissionRequest request) {
        CurrentUser owner = retireeGuard.requireRetiree();
        Contact contact = findOwnedContact(contactId, owner.userId());
        if (!contact.isActive()) {
            throw new ConflictException("Les permissions d'un contact desactive ne peuvent pas etre modifiees");
        }
        Optional<SharingPermission> existing =
                permissionRepository.findByContactIdAndCategory(contact.getId(), category);

        if (Boolean.TRUE.equals(request.granted())) {
            return grant(contact, category, existing, owner.userId());
        }
        return revoke(contact, category, existing, owner.userId());
    }

    private SharingPermissionResponse grant(Contact contact, DataCategory category,
                                            Optional<SharingPermission> existing, String performedBy) {
        if (existing.isPresent() && existing.get().isGranted()) {
            return permissionMapper.toResponse(existing.get()); // deja accordee : rien a faire
        }
        if (!StringUtils.hasText(contact.getLinkedUserId())) {
            throw new ConflictException(
                    "Ce contact n'a pas de compte WellNest lie : aucune permission ne peut lui etre accordee");
        }
        Instant now = Instant.now(clock);
        SharingPermission permission = existing.orElseGet(
                () -> new SharingPermission(contact, category, true, now, null, now));
        try {
            consentRecorder.grant(permission, performedBy, now);
        } catch (DataIntegrityViolationException e) {
            // Deux requetes simultanees ont tente de creer la meme permission (contact + categorie).
            throw new ConflictException("La permission a ete modifiee simultanement, veuillez reessayer");
        }
        return permissionMapper.toResponse(permission);
    }

    private SharingPermissionResponse revoke(Contact contact, DataCategory category,
                                             Optional<SharingPermission> existing, String performedBy) {
        if (existing.isEmpty()) {
            return new SharingPermissionResponse(null, contact.getId(), category, false, null, null, null);
        }
        SharingPermission permission = existing.get();
        if (!permission.isGranted()) {
            return permissionMapper.toResponse(permission); // deja revoquee : rien a faire
        }
        consentRecorder.revoke(permission, performedBy, Instant.now(clock));
        return permissionMapper.toResponse(permission);
    }

    /** Inexistant ou appartenant a un autre retraite : meme reponse 404. */
    private Contact findOwnedContact(Long id, String ownerId) {
        return contactRepository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Contact introuvable"));
    }
}