package com.dayora.account;

import com.dayora.auth.domain.User;
import com.dayora.auth.repository.UserRepository;
import com.dayora.auth.service.SessionService;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.security.limit.LoginGuard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

/**
 * Deletes an account with everything in it (E29-03). All user tables cascade from {@code users}. Shared groups are the
 * exception: other members still need the amounts for their balances, so those rows move to an anonymous placeholder.
 */
@Service
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final LoginGuard guard;
    private final JdbcTemplate jdbc;
    private final CacheManager caches;
    private final ApplicationEventPublisher events;
    private final SessionService sessions;

    public AccountService(UserRepository users, PasswordEncoder passwords, LoginGuard guard, JdbcTemplate jdbc,
                          CacheManager caches, ApplicationEventPublisher events, SessionService sessions) {
        this.users = users;
        this.passwords = passwords;
        this.guard = guard;
        this.jdbc = jdbc;
        this.caches = caches;
        this.events = events;
        this.sessions = sessions;
    }

    /** Published in the transaction; the files are removed after it was committed. */
    public record AccountDeleted(UUID userId) {
    }

    @Transactional
    public void delete(UUID userId, String password, String address) {
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("Account"));
        guard.attempt(user.getEmail(), address);
        if (!passwords.matches(password, user.getPasswordHash())) {
            throw new BadRequestException("WRONG_PASSWORD", "The password is not correct");
        }
        guard.succeeded(user.getEmail(), address);
        remove(user);
    }

    /** Removes the account and everything in it. The caller has checked that this is allowed. */
    @Transactional
    public void remove(User user) {
        UUID userId = user.getId();
        sessions.endAll(userId, null);
        users.flush();

        // groups in which nobody else has an account
        jdbc.update("""
                delete from expense_groups g
                where (g.created_by = ? or exists (select 1 from group_members m where m.group_id = g.id and m.user_id = ?))
                  and not exists (select 1 from group_members m where m.group_id = g.id and m.user_id <> ?)""",
                userId, userId, userId);
        if (sharesDataWithOthers(userId)) {
            moveToPlaceholder(userId);
        }
        // invitations that were never answered
        jdbc.update("delete from group_members where lower(invited_email) = lower(?)", user.getEmail());
        jdbc.update("insert into pending_file_deletions (owner_id) values (?)", userId);
        jdbc.update("delete from users where id = ?", userId);
        // cached figures would only expire after some minutes
        caches.getCacheNames().stream().map(caches::getCache).filter(Objects::nonNull).forEach(Cache::clear);
        events.publishEvent(new AccountDeleted(userId));
        log.info("Account {} deleted", userId);
    }

    private boolean sharesDataWithOthers(UUID userId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists (select 1 from expense_groups where created_by = ?)
                    or exists (select 1 from group_members where user_id = ?)
                    or exists (select 1 from shared_expenses where ? in (paid_by, created_by))
                    or exists (select 1 from shared_expense_shares where user_id = ?)
                    or exists (select 1 from settlements where ? in (from_user, to_user, created_by))""",
                Boolean.class, userId, userId, userId, userId, userId));
    }

    /** One placeholder per account, because an expense can have each user only once. Nobody can log in to it. */
    private void moveToPlaceholder(UUID userId) {
        UUID id = UUID.randomUUID();
        String email = "deleted-" + id + "@deleted.invalid";
        jdbc.update("insert into users (id, email, password_hash, name, role, enabled) values (?, ?, '!', 'Deleted user', 'USER', false)",
                id, email);
        jdbc.update("update expense_groups set created_by = ? where created_by = ?", id, userId);
        jdbc.update("update group_members set user_id = ?, invited_email = ?, status = 'LEFT' where user_id = ?", id, email, userId);
        jdbc.update("update group_members set invited_by = ? where invited_by = ?", id, userId);
        jdbc.update("update shared_expenses set paid_by = ? where paid_by = ?", id, userId);
        jdbc.update("update shared_expenses set created_by = ? where created_by = ?", id, userId);
        jdbc.update("update shared_expense_shares set user_id = ? where user_id = ?", id, userId);
        jdbc.update("update settlements set from_user = ? where from_user = ?", id, userId);
        jdbc.update("update settlements set to_user = ? where to_user = ?", id, userId);
        jdbc.update("update settlements set created_by = ? where created_by = ?", id, userId);
    }
}
