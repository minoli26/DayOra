package com.dayora.demo;

import com.dayora.account.AccountService;
import com.dayora.auth.dto.AuthDtos.RegisterRequest;
import com.dayora.auth.repository.UserProfileRepository;
import com.dayora.auth.repository.UserRepository;
import com.dayora.auth.service.AuthService;
import com.dayora.common.time.AppClock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Creates (or re-creates) the demo account with several months of realistic data (E00-11). Resetting deletes the
 * demo user the same way as any account and registers it again, so the normal sign-up flow
 * prepares the wallet and default categories before the contributors run.
 */
@Service
public class DemoSeeder {

    public static final String EMAIL = "demo@dayora.lk";
    public static final String PASSWORD = "Demo@2026";
    public static final String NAME = "Demo Student";
    static final long RANDOM_SEED = 20260901L;

    private static final Logger log = LoggerFactory.getLogger(DemoSeeder.class);

    private final UserRepository users;
    private final UserProfileRepository profiles;
    private final AuthService auth;
    private final AccountService accounts;
    private final List<SeedContributor> contributors;
    private final AppClock clock;

    public DemoSeeder(UserRepository users, UserProfileRepository profiles, AuthService auth,
                      AccountService accounts, List<SeedContributor> contributors, AppClock clock) {
        this.users = users;
        this.profiles = profiles;
        this.auth = auth;
        this.accounts = accounts;
        this.contributors = contributors.stream().sorted(Comparator.comparingInt(SeedContributor::order)).toList();
        this.clock = clock;
    }

    public record SeedResult(UUID userId, String email, String password, List<String> contributors) {
    }

    @Transactional
    public SeedResult reset() {
        users.findByEmailIgnoreCase(EMAIL).ifPresent(accounts::remove);
        UUID userId = auth.register(new RegisterRequest(NAME, EMAIL, PASSWORD)).user().id();
        profiles.findByUserId(userId).ifPresent(p -> {
            p.setOnboardingCompleted(true);
            p.setUserType(com.dayora.auth.domain.UserProfile.UserType.BOTH);
            p.setIncomeType(com.dayora.auth.domain.UserProfile.IncomeType.ALLOWANCE);
            p.setPaydayDay(1);
            p.setPreferredStudyTime(com.dayora.auth.domain.UserProfile.StudyTime.EVENING);
        });

        SeedContext ctx = SeedContext.create(userId, clock.today(), clock.zone(), RANDOM_SEED);
        for (SeedContributor c : contributors) {
            log.info("Demo seed: {}", c.name());
            c.seed(ctx);
        }
        return new SeedResult(userId, EMAIL, PASSWORD, contributors.stream().map(SeedContributor::name).toList());
    }
}
