package tn.esprit.ms5.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import tn.esprit.ms5.config.security.AccountLink;
import tn.esprit.ms5.config.security.CurrentUser;
import tn.esprit.ms5.config.security.CurrentUserProvider;
import tn.esprit.ms5.config.security.SecurityRole;
import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.entity.enums.ContactType;
import tn.esprit.ms5.exception.BadRequestException;
import tn.esprit.ms5.repository.ContactRepository;

class AccountLinkServiceTest {

    private static final String SENIOR = "senior-1";
    private static final String HIBA = "hiba-1";

    private ContactRepository contacts;
    private CurrentUserProvider users;
    private AccountLinkService service;

    @BeforeEach
    void setUp() {
        contacts = mock(ContactRepository.class);
        users = mock(CurrentUserProvider.class);
        service = new AccountLinkService(contacts, users,
                Clock.fixed(Instant.parse("2026-12-27T10:00:00Z"), ZoneOffset.UTC));
    }

    private Contact contact(String linkedUserId) {
        Contact c = new Contact(SENIOR, "Aziz", "Hiba", "Ben Youssef", ContactType.FAMILY);
        c.setLinkedUserId(linkedUserId);
        return c;
    }

    @Test
    void relieLeContactDeLaPersonneSuivieQuiPorteMonEmail() {
        Contact hiba = contact(null);
        when(users.requireCurrentUser()).thenReturn(new CurrentUser(HIBA, "Hiba", SecurityRole.CAREGIVER));
        when(users.accountLink()).thenReturn(Optional.of(new AccountLink("hiba@test.tn", SENIOR)));
        when(contacts.findByOwnerIdAndActiveTrueAndEmailIgnoreCase(SENIOR, "hiba@test.tn")).thenReturn(List.of(hiba));

        assertThat(service.linkMyAccount().linkedContacts()).isEqualTo(1);
        assertThat(hiba.getLinkedUserId()).isEqualTo(HIBA);
    }

    @Test
    void neTouchePasUnContactDejaRelieAUnAutreCompte() {
        Contact other = contact("quelqu-un-d-autre");
        when(users.requireCurrentUser()).thenReturn(new CurrentUser(HIBA, "Hiba", SecurityRole.CAREGIVER));
        when(users.accountLink()).thenReturn(Optional.of(new AccountLink("hiba@test.tn", SENIOR)));
        when(contacts.findByOwnerIdAndActiveTrueAndEmailIgnoreCase(SENIOR, "hiba@test.tn")).thenReturn(List.of(other));

        assertThat(service.linkMyAccount().linkedContacts()).isZero();
        assertThat(other.getLinkedUserId()).isEqualTo("quelqu-un-d-autre");
    }

    @Test
    void refuseUnePersonneRetraitee() {
        when(users.requireCurrentUser()).thenReturn(new CurrentUser(SENIOR, "Aziz", SecurityRole.RETIREE));
        assertThatThrownBy(() -> service.linkMyAccount()).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void refuseUnCompteQueLAdministrateurNAPasValide() {
        when(users.requireCurrentUser()).thenReturn(new CurrentUser(HIBA, "Hiba", SecurityRole.CAREGIVER));
        when(users.accountLink()).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.linkMyAccount()).isInstanceOf(BadRequestException.class);
    }
}
