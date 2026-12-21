package com.adoptr.adoptr.moderation.repository;

import com.adoptr.adoptr.moderation.model.ModerationAction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ModerationActionRepository extends JpaRepository<ModerationAction, Long> {

    Optional<ModerationAction> findFirstByPublicationIdOrderByCreatedAtDescIdDesc(Long publicationId);
}
