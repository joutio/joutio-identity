package com.joutio.identity.domain.query;

import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.identifier.AccountDeletionIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.model.SuspensionReinstatementReason;
import com.joutio.identity.domain.model.UserSuspensionReason;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserTest {

    private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");
    private static final UserIdentifier USER = new UserIdentifier("user-1");
    private static final EmailAddress EMAIL = new EmailAddress("user@joutio.dev");
    private static final UserIdentifier ADMIN = new UserIdentifier("admin-1");
    private static final UserPremiumIdentifier PREMIUM = new UserPremiumIdentifier("premium-1");
    private static final UserPremiumIdentifier NEXT_PREMIUM = new UserPremiumIdentifier("premium-2");
    private static final UserSuspensionIdentifier SUSPENSION = new UserSuspensionIdentifier("suspension-1");

    private final User registered = User.registered(
            new UserEvent.UserRegisteredEvent(USER, EMAIL, SocialProvider.GOOGLE, NOW), 0);

    @Test
    void registered_isAnActiveAccountAtVersionZero() {
        assertEquals(AccountStatus.ACTIVE, registered.status());
        assertEquals(Set.of(SocialProvider.GOOGLE), registered.linkedSocialAccounts());
        assertEquals(0, registered.version());
    }

    @Test
    void apply_suspensionThenReinstatement_keepsTheSuspensionTrace() {
        User suspended = registered.apply(new UserEvent.UserSuspendedEvent(USER, EMAIL, SUSPENSION,
                UserSuspensionReason.SPAM, new ModerationNote("note"), ADMIN, NOW, null), 1);
        User reinstated = suspended.apply(new UserEvent.UserReinstatedEvent(USER, EMAIL, SUSPENSION,
                SuspensionReinstatementReason.MANUAL, null, ADMIN, NOW.plusSeconds(60)), 2);

        assertTrue(suspended.suspended(NOW));
        assertEquals(AccountStatus.ACTIVE, reinstated.status());
        assertNull(reinstated.currentSuspension());
        assertEquals(NOW.plusSeconds(60), reinstated.suspensions().getFirst().reinstatedAt());
        assertEquals(2, reinstated.version());
    }

    @Test
    void apply_premiumExpiry_advancesTheVersionOnly() {
        User granted = registered.apply(new UserEvent.UserPremiumGrantedEvent(USER, PREMIUM, PremiumSource.MANUAL,
                NOW.plusSeconds(60), ADMIN, NOW), 1);
        User expired = granted.apply(new UserEvent.UserPremiumExpiredEvent(USER, PREMIUM, NOW.plusSeconds(60)), 2);

        assertEquals(granted.toBuilder().version(2).build(), expired);
        assertFalse(expired.premiumActive(NOW.plusSeconds(60)));
    }

    @Test
    void apply_staff_followsTheGrantAndTheRevocation() {
        User granted = registered.apply(new UserEvent.UserStaffGrantedEvent(USER, ADMIN, NOW), 1);
        User revoked = granted.apply(new UserEvent.UserStaffRevokedEvent(USER, ADMIN, NOW), 2);

        assertTrue(granted.staff());
        assertFalse(revoked.staff());
        assertEquals(2, revoked.version());
    }

    @Test
    void apply_premium_isEffectiveUntilRevoked_andStaysInTheHistory() {
        User granted = registered.apply(new UserEvent.UserPremiumGrantedEvent(USER, PREMIUM, PremiumSource.MANUAL,
                null, ADMIN, NOW), 1);
        User revoked = granted.apply(new UserEvent.UserPremiumRevokedEvent(USER, PREMIUM, new ModerationNote("refund"), ADMIN, NOW), 2);
        User regranted = revoked.apply(new UserEvent.UserPremiumGrantedEvent(USER, NEXT_PREMIUM,
                PremiumSource.MANUAL, null, ADMIN, NOW.plusSeconds(60)), 3);

        assertTrue(granted.premiumActive(NOW));
        assertFalse(revoked.premiumActive(NOW));
        assertNull(revoked.currentPremium());
        assertEquals(new ModerationNote("refund"), revoked.premiums().getFirst().revocationNote());
        assertEquals(2, regranted.premiums().size());
        assertEquals(NEXT_PREMIUM, regranted.currentPremium().premiumId());
    }

    @Test
    void account_hidesTheNotesAndAuthors() {
        User suspended = registered.apply(new UserEvent.UserSuspendedEvent(USER, EMAIL, SUSPENSION,
                UserSuspensionReason.SPAM, new ModerationNote("internal"), ADMIN, NOW, null), 1);

        UserAccount account = UserAccount.of(suspended);

        assertEquals(new UserAccount.Suspension(SUSPENSION, UserSuspensionReason.SPAM, NOW, null),
                account.suspension());
        assertNull(account.premium());
        assertEquals(1, account.version());
    }

    @Test
    void apply_deletion_anonymizesTheAccount() {
        User deleted = registered.apply(new UserEvent.UserAccountDeletedEvent(USER,
                new AccountDeletionIdentifier("deletion-1"), NOW), 3);

        assertEquals(AccountStatus.DELETED, deleted.status());
        assertEquals(new EmailAddress("deleted-user-1@invalid.local"), deleted.email());
        assertTrue(deleted.linkedSocialAccounts().isEmpty());
        assertTrue(deleted.premiums().isEmpty());
        assertEquals(3, deleted.version());
    }
}
