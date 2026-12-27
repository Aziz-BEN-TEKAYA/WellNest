package tn.esprit.ms5.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.entity.SharingPermission;
import tn.esprit.ms5.entity.enums.DataCategory;

public interface SharingPermissionRepository extends JpaRepository<SharingPermission, Long> {

    List<SharingPermission> findByContactId(Long contactId);

    Optional<SharingPermission> findByContactIdAndCategory(Long contactId, DataCategory category);

    /** Permissions actuellement accordees (utile pour la revocation en cascade a la desactivation). */
    List<SharingPermission> findByContactIdAndGrantedTrue(Long contactId);

    /** Aidants actifs, avec compte lie, a qui le senior a accorde cette categorie. */
    @Query("""
            select p.contact from SharingPermission p
            where p.contact.ownerId = :ownerId
              and p.contact.active = true
              and p.contact.caregiver = true
              and p.contact.linkedUserId is not null
              and p.category = :category
              and p.granted = true
            order by p.contact.id
            """)
    List<Contact> findAuthorizedCaregivers(@Param("ownerId") String ownerId,
                                           @Param("category") DataCategory category);
}
