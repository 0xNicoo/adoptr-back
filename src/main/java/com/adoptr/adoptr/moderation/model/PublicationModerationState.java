package com.adoptr.adoptr.moderation.model;

import com.adoptr.adoptr.publication.model.Publication;

public enum PublicationModerationState {
    ACTIVE, DELETED_BY_OWNER, REMOVED_BY_MODERATION;

    public static PublicationModerationState of(Publication publication) {
        if (publication.getModerationRemovedAt() != null) {
            return REMOVED_BY_MODERATION;
        }
        if (publication.getDeletedAt() != null) {
            return DELETED_BY_OWNER;
        }
        return ACTIVE;
    }
}
