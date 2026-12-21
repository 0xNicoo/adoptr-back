package com.adoptr.adoptr.moderation.repository;

import com.adoptr.adoptr.adoption.model.AdoptionPublication;
import com.adoptr.adoptr.adoption.model.AdoptionStatus;
import com.adoptr.adoptr.adoption.model.PetSex;
import com.adoptr.adoptr.adoption.model.PetSize;
import com.adoptr.adoptr.adoption.model.Species;
import com.adoptr.adoptr.adoption.repository.AdoptionPublicationRepository;
import com.adoptr.adoptr.location.model.Locality;
import com.adoptr.adoptr.location.model.Province;
import com.adoptr.adoptr.location.repository.LocalityRepository;
import com.adoptr.adoptr.location.repository.ProvinceRepository;
import com.adoptr.adoptr.moderation.model.ModerationAction;
import com.adoptr.adoptr.moderation.model.ModerationActionType;
import com.adoptr.adoptr.publication.model.PublicationType;
import com.adoptr.adoptr.user.model.User;
import com.adoptr.adoptr.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ModerationActionRepositoryTest {

    private static final LocalDateTime T0 = LocalDateTime.of(2026, 11, 7, 10, 0);

    @Autowired
    private ModerationActionRepository repository;

    @Autowired
    private AdoptionPublicationRepository adoptionRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProvinceRepository provinceRepository;

    @Autowired
    private LocalityRepository localityRepository;

    private User user(String externalId) {
        User user = new User();
        user.setProvider("google");
        user.setProviderUserId("moderation-test-" + externalId);
        user.setEmail(externalId + "@example.com");
        user.setName(externalId);
        return userRepository.save(user);
    }

    private AdoptionPublication publication(User owner) {
        Province province = new Province();
        province.setId(992L);
        province.setName("Provincia de moderación");
        provinceRepository.save(province);
        Locality locality = new Locality();
        locality.setId(992_000_001L);
        locality.setName("Localidad de moderación");
        locality.setDisplayName("Localidad de moderación");
        locality.setSearchName("localidad de moderacion");
        locality.setProvince(province);
        localityRepository.save(locality);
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
        p.setStatus(AdoptionStatus.AVAILABLE);
        return adoptionRepository.save(p);
    }

    private ModerationAction action(AdoptionPublication publication, User moderator, ModerationActionType type,
                                    LocalDateTime createdAt) {
        ModerationAction action = new ModerationAction();
        action.setPublication(publication);
        action.setModerator(moderator);
        action.setType(type);
        action.setReason(type == ModerationActionType.REMOVED ? "Estafa" : null);
        action.setCreatedAt(createdAt);
        return repository.save(action);
    }

    @Test
    void ultimaAccionDeLaPublicacion() {
        User moderator = user("moderator");
        AdoptionPublication luna = publication(user("owner"));
        action(luna, moderator, ModerationActionType.REMOVED, T0);
        action(luna, moderator, ModerationActionType.RESTORED, T0.plusHours(1));
        repository.flush();

        assertThat(repository.findFirstByPublicationIdOrderByCreatedAtDescIdDesc(luna.getId()))
                .get()
                .extracting(ModerationAction::getType)
                .isEqualTo(ModerationActionType.RESTORED);
    }
}
