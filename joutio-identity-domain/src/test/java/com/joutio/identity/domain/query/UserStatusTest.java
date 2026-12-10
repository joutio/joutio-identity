package com.joutio.identity.domain.query;

import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.model.UserSuspensionReason;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserStatusTest {

    private static final UserIdentifier USER = new UserIdentifier("user-1");
    private static final EmailAddress EMAIL = new EmailAddress("u@joutio.dev");
    private static final UserIdentifier ADMIN = new UserIdentifier("admin-1");
    private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant UNTIL = Instant.parse("2026-12-31T00:00:00Z");

    @Test
    void of_keepsOnlyThePublicPartOfTheAccount() {
        User user = User.registered(new UserEvent.UserRegisteredEvent(USER, EMAIL, null, AT), 0)
                .apply(new UserEvent.UserSuspendedEvent(USER, EMAIL, new UserSuspensionIdentifier("s1"),
                        UserSuspensionReason.SPAM, new ModerationNote("note"), ADMIN, AT, UNTIL), 1)
                .apply(new UserEvent.UserPremiumGrantedEvent(USER, new UserPremiumIdentifier("premium-1"), PremiumSource.MANUAL, null,
                        ADMIN, AT), 2);

        UserStatus status = UserStatus.of(user);

        assertEquals(new UserStatus(USER, AccountStatus.SUSPENDED, UNTIL, true, null, 2), status);
    }

    @Test
    void aPrivateFact_leavesWhatOthersSee() {
        User user = User.registered(new UserEvent.UserRegisteredEvent(USER, EMAIL, null, AT), 0);
        User next = user.apply(new UserEvent.UserBirthDateUpdatedEvent(USER, LocalDate.of(2000, 1, 1), USER, AT), 1);

        assertTrue(UserStatus.of(next).sameForOthers(UserStatus.of(user)));
    }

    @Test
    void aSuspension_changesWhatOthersSee() {
        User user = User.registered(new UserEvent.UserRegisteredEvent(USER, EMAIL, null, AT), 0);
        User next = user.apply(new UserEvent.UserSuspendedEvent(USER, EMAIL, new UserSuspensionIdentifier("s1"),
                UserSuspensionReason.SPAM, new ModerationNote("note"), ADMIN, AT, UNTIL), 1);

        assertFalse(UserStatus.of(next).sameForOthers(UserStatus.of(user)));
    }
}
