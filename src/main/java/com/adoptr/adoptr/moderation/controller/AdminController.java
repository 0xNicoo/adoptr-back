package com.adoptr.adoptr.moderation.controller;

import com.adoptr.adoptr.moderation.dto.response.ModeratorDTO;
import com.adoptr.adoptr.moderation.service.ModerationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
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
}
