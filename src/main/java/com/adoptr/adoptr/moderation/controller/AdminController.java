package com.adoptr.adoptr.moderation.controller;

import com.adoptr.adoptr.moderation.dto.request.RemovalDTOin;
import com.adoptr.adoptr.moderation.dto.response.ModeratedPublicationDTO;
import com.adoptr.adoptr.moderation.dto.response.ModeratorDTO;
import com.adoptr.adoptr.moderation.dto.response.ReportedPublicationDTO;
import com.adoptr.adoptr.moderation.model.ReportedFilter;
import com.adoptr.adoptr.moderation.service.ModerationService;
import com.adoptr.adoptr.shared.dto.PageDTO;
import com.adoptr.adoptr.shared.util.Paging;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin")
public class AdminController {

    private final ModerationService moderationService;

    public AdminController(ModerationService moderationService) {
        this.moderationService = moderationService;
    }

    @GetMapping("/me")
    public ModeratorDTO me() {
        return moderationService.me();
    }

    @GetMapping("/reported-publications")
    public PageDTO<ReportedPublicationDTO> reportedPublications(
            @RequestParam(defaultValue = "PENDING") ReportedFilter filter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + Paging.DEFAULT_PAGE_SIZE) int pageSize) {
        return moderationService.reportedPublications(filter, page, pageSize);
    }

    @GetMapping("/publications/{id}")
    public ModeratedPublicationDTO publication(@PathVariable Long id) {
        return moderationService.publication(id);
    }

    @PostMapping("/publications/{id}/removal")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long id, @Valid @RequestBody RemovalDTOin request) {
        moderationService.remove(id, request);
    }

    @DeleteMapping("/publications/{id}/removal")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restore(@PathVariable Long id) {
        moderationService.restore(id);
    }

    @PostMapping("/reports/{id}/dismissal")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void dismissReport(@PathVariable Long id) {
        moderationService.dismissReport(id);
    }
}
