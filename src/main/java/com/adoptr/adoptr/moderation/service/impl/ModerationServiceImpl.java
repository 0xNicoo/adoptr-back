package com.adoptr.adoptr.moderation.service.impl;

import com.adoptr.adoptr.moderation.dto.response.ModeratorDTO;
import com.adoptr.adoptr.moderation.service.ModerationService;
import com.adoptr.adoptr.moderation.service.ModeratorAccess;
import com.adoptr.adoptr.user.model.User;
import org.springframework.stereotype.Service;

@Service
public class ModerationServiceImpl implements ModerationService {

    private final ModeratorAccess moderatorAccess;

    public ModerationServiceImpl(ModeratorAccess moderatorAccess) {
        this.moderatorAccess = moderatorAccess;
    }

    @Override
    public ModeratorDTO me() {
        User moderator = moderatorAccess.requireModerator();
        return new ModeratorDTO(moderator.getId(), moderator.getName(), moderator.getEmail());
    }
}
