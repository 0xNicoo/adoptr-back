package com.adoptr.adoptr.moderation.dto.response;

import com.adoptr.adoptr.adoption.dto.response.AdoptionSummaryDTO;
import com.adoptr.adoptr.adoption.dto.response.OwnerDTO;
import com.adoptr.adoptr.moderation.model.PublicationModerationState;

import java.util.List;

public record ModeratedPublicationDTO(AdoptionSummaryDTO publication,
                                      String description,
                                      List<String> photoUrls,
                                      OwnerDTO owner,
                                      PublicationModerationState state,
                                      RemovalDTO removal,
                                      List<ModeratedReportDTO> reports) {
}
