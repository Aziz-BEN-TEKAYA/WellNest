package tn.esprit.ms5.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import tn.esprit.ms5.entity.Contact;

/**
 * Pas de suppression physique : le service ne doit jamais appeler delete (regle de conception).
 * Toutes les recherches sont filtrees par ownerId : un retraite ne voit que ses contacts.
 */
public interface ContactRepository extends JpaRepository<Contact, Long> {

    List<Contact> findByOwnerId(String ownerId);

    List<Contact> findByOwnerIdAndActiveTrue(String ownerId);

    Optional<Contact> findByIdAndOwnerId(Long id, String ownerId);

    /** Creation : e-mail deja utilise par un contact ACTIF de ce retraite (casse ignoree) ? */
    boolean existsByOwnerIdAndActiveTrueAndEmailIgnoreCase(String ownerId, String email);

    /** Modification : meme controle en excluant le contact en cours de modification. */
    boolean existsByOwnerIdAndActiveTrueAndEmailIgnoreCaseAndIdNot(String ownerId, String email, Long id);

    /** Lien d'un compte : contacts actifs d'un retraite qui portent cet e-mail (casse ignoree). */
    List<Contact> findByOwnerIdAndActiveTrueAndEmailIgnoreCase(String ownerId, String email);

    // POINT D'EXTENSION (T2/T4) : a la desactivation d'un contact, le service annulera aussi ses
    // visites futures PLANNED et ses invitations PENDING. Ces entites n'existent pas encore.
}
