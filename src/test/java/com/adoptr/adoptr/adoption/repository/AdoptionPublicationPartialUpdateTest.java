package com.adoptr.adoptr.adoption.repository;

import com.adoptr.adoptr.adoption.model.AdoptionPublication;
import com.adoptr.adoptr.adoption.model.AdoptionStatus;
import com.adoptr.adoptr.adoption.model.PetSex;
import com.adoptr.adoptr.adoption.model.PetSize;
import com.adoptr.adoptr.adoption.model.Species;
import com.adoptr.adoptr.location.model.Locality;
import com.adoptr.adoptr.location.model.Province;
import com.adoptr.adoptr.location.repository.LocalityRepository;
import com.adoptr.adoptr.location.repository.ProvinceRepository;
import com.adoptr.adoptr.publication.model.PublicationType;
import com.adoptr.adoptr.user.model.User;
import com.adoptr.adoptr.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AdoptionPublicationPartialUpdateTest {

    private static final LocalDateTime T0 = LocalDateTime.of(2026, 11, 7, 12, 0);
    private static final LocalDateTime T1 = T0.plusMinutes(5);

    @Autowired
    private AdoptionPublicationRepository adoptionRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProvinceRepository provinceRepository;

    @Autowired
    private LocalityRepository localityRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void unaEdicionDelDuenoConDatosViejosNoDeshaceLaEliminacionPorModeracion() {
        Long id = savedPublication().getId();
        entityManager.flush();
        entityManager.clear();
        AdoptionPublication loadedByOwner = adoptionRepository.findById(id).orElseThrow();

        entityManager.createNativeQuery("""
                update publication set deleted_at = :at, moderation_removed_at = :at where id = :id
                """)
                .setParameter("at", T1)
                .setParameter("id", id)
                .executeUpdate();

        loadedByOwner.setStatus(AdoptionStatus.ADOPTED);
        loadedByOwner.setUpdatedAt(T1);
        adoptionRepository.saveAndFlush(loadedByOwner);

        Object[] row = (Object[]) entityManager.createNativeQuery("""
                select deleted_at, moderation_removed_at from publication where id = :id
                """)
                .setParameter("id", id)
                .getSingleResult();
        assertThat(row[0]).isNotNull();
        assertThat(row[1]).isNotNull();
    }

    private AdoptionPublication savedPublication() {
        Province province = new Province();
        province.setId(994L);
        province.setName("Provincia de edición parcial");
        provinceRepository.save(province);
        Locality locality = new Locality();
        locality.setId(994_000_001L);
        locality.setName("Localidad de edición parcial");
        locality.setDisplayName("Localidad de edición parcial");
        locality.setSearchName("localidad de edicion parcial");
        locality.setProvince(province);
        localityRepository.save(locality);
        User owner = new User();
        owner.setProvider("google");
        owner.setProviderUserId("partial-update-owner");
        owner.setEmail("partial-update-owner@example.com");
        owner.setName("owner");
        userRepository.save(owner);

        AdoptionPublication p = new AdoptionPublication();
        p.setType(PublicationType.ADOPTION);
        p.setAuthor(owner);
        p.setLocality(locality);
        p.setDescription("Muy cariñosa.");
        p.setCreatedAt(T0);
        p.setUpdatedAt(T0);
        p.setPetName("Luna");
        p.setSpecies(Species.DOG);
        p.setSex(PetSex.FEMALE);
        p.setSize(PetSize.MEDIUM);
        p.setEstimatedBirthDate(LocalDate.of(2024, 3, 1));
        p.setVaccinated(true);
        p.setDewormed(true);
        p.setNeutered(false);
        p.setStatus(AdoptionStatus.AVAILABLE);
        return adoptionRepository.save(p);
    }
}
