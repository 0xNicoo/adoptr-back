package com.adoptr.adoptr.report.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReportDTOin {

    @NotNull
    private Long publicationId;

    @NotBlank
    @Size(max = 40)
    private String reasonCode;

    @Size(max = 500)
    private String comment;
}
