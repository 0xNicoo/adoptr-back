package com.adoptr.adoptr.moderation.service;

import com.adoptr.adoptr.moderation.dto.request.RemovalDTOin;
import com.adoptr.adoptr.moderation.dto.response.ModeratedPublicationDTO;
import com.adoptr.adoptr.moderation.dto.response.ModeratorDTO;
import com.adoptr.adoptr.moderation.dto.response.ReportedPublicationDTO;
import com.adoptr.adoptr.moderation.model.ReportedFilter;
import com.adoptr.adoptr.shared.dto.PageDTO;

public interface ModerationService {

    ModeratorDTO me();

    PageDTO<ReportedPublicationDTO> reportedPublications(ReportedFilter filter, int page, int pageSize);

    ModeratedPublicationDTO publication(Long publicationId);

    void remove(Long publicationId, RemovalDTOin request);

    void restore(Long publicationId);

    void dismissReport(Long reportId);
}
