package com.dayora.auth;

import com.dayora.auth.domain.User;
import com.dayora.auth.domain.UserProfile;
import com.dayora.auth.repository.UserProfileRepository;
import com.dayora.auth.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Public, read-only API of the auth module for other modules (finance reads payday and display names).
 * Other modules must use this instead of the auth repositories.
 */
@Service
@Transactional(readOnly = true)
public class UserDirectory {

    private final UserRepository users;
    private final UserProfileRepository profiles;

    public UserDirectory(UserRepository users, UserProfileRepository profiles) {
        this.users = users;
        this.profiles = profiles;
    }

    public record UserSummary(UUID id, String name, String email) {
    }

    public Optional<UserSummary> findByEmail(String email) {
        return users.findByEmailIgnoreCase(email.trim().toLowerCase(Locale.ROOT)).map(UserDirectory::summary);
    }

    public Map<UUID, UserSummary> summaries(Collection<UUID> ids) {
        return users.findAllById(ids).stream().map(UserDirectory::summary)
                .collect(Collectors.toMap(UserSummary::id, Function.identity()));
    }

    /** Day of month when salary / allowance arrives, if the user set it during onboarding. */
    public Optional<Integer> paydayDay(UUID userId) {
        return profiles.findByUserId(userId).map(UserProfile::getPaydayDay);
    }

    public Optional<UserProfile> profile(UUID userId) {
        return profiles.findByUserId(userId);
    }

    /** Every user id, for nightly per-user jobs (calendar conflict scan, insights, summaries). */
    public List<UUID> allUserIds() {
        return users.findAllIds();
    }

    private static UserSummary summary(User u) {
        return new UserSummary(u.getId(), u.getName(), u.getEmail());
    }
}
