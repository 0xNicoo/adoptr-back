package com.adoptr.adoptr.moderation.service;

import com.adoptr.adoptr.shared.exception.custom.ForbiddenException;
import com.adoptr.adoptr.shared.exception.custom.UnauthorizedException;
import com.adoptr.adoptr.shared.exception.error.CommonError;
import com.adoptr.adoptr.shared.util.MembershipSupport;
import com.adoptr.adoptr.user.model.User;
import com.adoptr.adoptr.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class ModeratorAccess {

    private final Set<String> moderatorEmails;
    private final MembershipSupport membershipSupport;
    private final UserRepository userRepository;

    public ModeratorAccess(@Value("${app.moderation.moderator-emails:}") String moderatorEmails,
                           MembershipSupport membershipSupport,
                           UserRepository userRepository) {
        this.moderatorEmails = Arrays.stream(moderatorEmails.split(","))
                .map(ModeratorAccess::normalize)
                .filter(email -> !email.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        this.membershipSupport = membershipSupport;
        this.userRepository = userRepository;
    }

    public boolean isModerator(String email) {
        return email != null && moderatorEmails.contains(normalize(email));
    }

    public User requireModerator() {
        User user = userRepository.findById(membershipSupport.getUserId())
                .orElseThrow(() -> new UnauthorizedException(CommonError.UNAUTHENTICATED));
        if (!isModerator(user.getEmail())) {
            throw new ForbiddenException(CommonError.ACCESS_DENIED);
        }
        return user;
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
