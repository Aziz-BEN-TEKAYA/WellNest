package tn.esprit.ms5.service;

import java.time.Clock;
import java.time.Instant;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms5.config.security.AccountLink;
import tn.esprit.ms5.config.security.CurrentUser;
import tn.esprit.ms5.config.security.CurrentUserProvider;
import tn.esprit.ms5.config.security.SecurityRole;
import tn.esprit.ms5.dto.contact.AccountLinkResponse;
import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.exception.BadRequestException;
import tn.esprit.ms5.repository.ContactRepository;

/**
 * Relie un proche (aidant ou professionnel) au contact que la personne retraitee a cree pour lui.
 * Trois conditions : role CAREGIVER ou SPECIALIST, contact appartenant a la personne suivie
 * (followed_user_id) et meme e-mail. Un contact deja relie a un AUTRE compte n'est jamais modifie.
 * Appeler plusieurs fois ne change rien (idempotent).
 */
@Service
public class AccountLinkService {

    private final ContactRepository contactRepository;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    public AccountLinkService(ContactRepository contactRepository,
                              CurrentUserProvider currentUserProvider,
                              Clock clock) {
        this.contactRepository = contactRepository;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    @Transactional
    public AccountLinkResponse linkMyAccount() {
        CurrentUser user = currentUserProvider.requireCurrentUser();
        if (user.role() != SecurityRole.CAREGIVER && user.role() != SecurityRole.SPECIALIST) {
            throw new AccessDeniedException("Reserve aux proches aidants et aux professionnels de sante");
        }
        AccountLink link = currentUserProvider.accountLink()
                .orElseThrow(() -> new BadRequestException(
                        "Votre compte n'est relie a aucune personne retraitee : "
                                + "l'administrateur doit d'abord valider votre inscription"));

        Instant now = Instant.now(clock);
        int linked = 0;
        for (Contact contact : contactRepository.findByOwnerIdAndActiveTrueAndEmailIgnoreCase(
                link.followedUserId(), link.email())) {
            if (contact.getLinkedUserId() == null) {
                contact.setLinkedUserId(user.userId());
                contact.setUpdatedAt(now);          // sauvegarde a la fin de la transaction (dirty checking)
                linked++;
            } else if (contact.getLinkedUserId().equals(user.userId())) {
                linked++;                            // deja relie a ce compte
            }
        }
        return new AccountLinkResponse(link.followedUserId(), linked);
    }
}
