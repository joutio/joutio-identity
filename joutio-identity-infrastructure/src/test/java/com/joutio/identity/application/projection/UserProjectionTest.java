package com.joutio.identity.application.projection;

import com.joutio.identity.domain.model.AccountPolicy;
import com.joutio.identity.domain.model.AccountResponse;
import com.joutio.identity.domain.query.UserQuery;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.model.UserPremium;
import com.joutio.identity.domain.model.SuspensionReinstatementReason;
import com.joutio.identity.domain.model.User;
import com.joutio.identity.domain.model.UserSuspension;
import com.joutio.identity.domain.model.UserResponse;
import com.joutio.identity.domain.model.UserSuspensionReason;
import com.joutio.axon.autoconfigure.erasure.AxonEventStoreErasureService;
import com.joutio.identity.application.service.AccountDeletionCleanupService;
import com.joutio.identity.domain.port.out.UserRepositoryPort;
import com.joutio.identity.domain.event.UserEvent.UserAccountDeletedEvent;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserProjectionTest {

    private static final Instant AT = Instant.parse("2026-10-03T18:02:00Z");

    private final UserRepositoryPort repository = mock(UserRepositoryPort.class);
    private final AccountDeletionCleanupService deletionCleanupService = mock(AccountDeletionCleanupService.class);
    private final AxonEventStoreErasureService eventStoreErasureService = mock(AxonEventStoreErasureService.class);
    private final QueryUpdateEmitter emitter = mock(QueryUpdateEmitter.class);
    private final AccountPolicy policy = new AccountPolicy(null, "2026-11-15");
    private final UserProjection projection = new UserProjection(
            repository, deletionCleanupService, eventStoreErasureService, emitter, policy);

    @Test
    void suspension_updatesStatusAndMetadata() {
        when(repository.findById("user-1")).thenReturn(Optional.of(activeUser()));

        projection.on(new UserEvent.UserSuspendedEvent(
                "user-1", "user@joutio.dev", "s1",
                UserSuspensionReason.HARASSMENT, "internal", "admin-1", AT, null), 7);

        User saved = captureSaved();
        assertThat(saved.status()).isEqualTo(AccountStatus.SUSPENDED);
        assertThat(saved.suspension().suspensionId()).isEqualTo("s1");
        assertThat(saved.suspension().reason()).isEqualTo(UserSuspensionReason.HARASSMENT);
        assertThat(saved.suspension().permanent()).isTrue();
    }

    @Test
    void birthDateSet_isProjectedAndSurvivesSuspension() {
        java.time.LocalDate birthDate = java.time.LocalDate.parse("1998-03-04");
        when(repository.findById("user-1")).thenReturn(Optional.of(activeUser()));
        projection.on(new UserEvent.UserBirthDateSetEvent("user-1", birthDate, "user-1", AT), 7);
        User withBirthDate = captureSaved();
        assertThat(withBirthDate.birthDate()).isEqualTo(birthDate);

        org.mockito.Mockito.reset(repository);
        when(repository.findById("user-1")).thenReturn(Optional.of(withBirthDate));
        projection.on(new UserEvent.UserSuspendedEvent(
                "user-1", "user@joutio.dev", "s1",
                UserSuspensionReason.HARASSMENT, null, "admin-1", AT, null), 7);
        assertThat(captureSaved().birthDate()).isEqualTo(birthDate);
    }

    @Test
    void accountDeletion_erasesBirthDate() {
        when(repository.findById("user-1")).thenReturn(Optional.of(activeUser().withBirthDate(java.time.LocalDate.parse("1998-03-04"))));
        projection.on(new UserAccountDeletedEvent("user-1", "deletion-1", AT), 7);
        assertThat(captureSaved().birthDate()).isNull();
    }

    @Test
    void accountDeletion_anonymizesAccountAndPurgesEventStore() {
        when(repository.findById("user-1")).thenReturn(Optional.of(activeUser()));

        projection.on(new UserAccountDeletedEvent(
                "user-1", "deletion-1", AT.plusSeconds(120)), 7);

        User saved = captureSaved();
        assertThat(saved.status()).isEqualTo(AccountStatus.DELETED);
        assertThat(saved.email()).isEqualTo("deleted-user-1@invalid.local");
        assertThat(saved.linkedSocialAccounts()).isEmpty();
        verify(deletionCleanupService).cleanup(
                "user-1", "user@joutio.dev", "deletion-1", AT.plusSeconds(120));
        verify(eventStoreErasureService).eraseAggregates(java.util.List.of("user-1"));
    }

    @Test
    void reinstatement_returnsToActiveAndKeepsHistory() {
        User suspended = new User(
                "user-1", "user@joutio.dev", Set.of(), AT, AccountStatus.SUSPENDED,
                new UserSuspension("s1", UserSuspensionReason.SPAM, "note", "admin-1",
                        AT, null, null, null, null, null));
        when(repository.findById("user-1")).thenReturn(Optional.of(suspended));

        projection.on(new UserEvent.UserReinstatedEvent(
                "user-1", "user@joutio.dev", "s1",
                SuspensionReinstatementReason.MANUAL, "appeal", "admin-1", AT.plusSeconds(60)), 7);

        User saved = captureSaved();
        assertThat(saved.status()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(saved.suspension().reinstatedAt()).isEqualTo(AT.plusSeconds(60));
        assertThat(saved.suspension().reinstatedBy()).isEqualTo("admin-1");
        assertThat(saved.suspension().reinstatementNote()).isEqualTo("appeal");
    }

    @Test
    void socialProviderLink_preservesSuspensionStatus() {
        User suspended = new User(
                "user-1", "user@joutio.dev", Set.of(), AT, AccountStatus.SUSPENDED,
                new UserSuspension("s1", UserSuspensionReason.SPAM, null, "admin-1",
                        AT, null, null, null, null, null));
        when(repository.findById("user-1")).thenReturn(Optional.of(suspended));

        projection.on(new UserEvent.SocialProviderLinkedEvent(
                "user-1", com.joutio.identity.domain.model.SocialProvider.GOOGLE, AT), 7);

        User saved = captureSaved();
        assertThat(saved.status()).isEqualTo(AccountStatus.SUSPENDED);
        assertThat(saved.suspension().suspensionId()).isEqualTo("s1");
    }

    @Test
    void premiumGrant_storesGrantAndKeepsStatus() {
        when(repository.findById("user-1")).thenReturn(Optional.of(activeUser()));

        projection.on(new UserEvent.UserPremiumGrantedEvent(
                "user-1", PremiumSource.MANUAL, AT.plusSeconds(3600), "admin-1", AT), 7);

        User saved = captureSaved();
        assertThat(saved.status()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(saved.premium()).isEqualTo(
                new UserPremium(PremiumSource.MANUAL, AT.plusSeconds(3600), "admin-1", AT));
        assertThat(saved.premiumActive(AT.plusSeconds(60))).isTrue();
    }

    @Test
    void premiumRevoke_clearsGrant() {
        User premium = new User("user-1", "user@joutio.dev", Set.of(), AT, AccountStatus.ACTIVE, null,
                new UserPremium(PremiumSource.MANUAL, null, "admin-1", AT));
        when(repository.findById("user-1")).thenReturn(Optional.of(premium));

        projection.on(new UserEvent.UserPremiumRevokedEvent(
                "user-1", PremiumSource.MANUAL, null, "admin-1", AT.plusSeconds(60)), 7);

        assertThat(captureSaved().premium()).isNull();
    }

    @Test
    void suspension_keepsPremiumGrant() {
        UserPremium grant = new UserPremium(PremiumSource.MANUAL, null, "admin-1", AT);
        when(repository.findById("user-1")).thenReturn(Optional.of(
                new User("user-1", "user@joutio.dev", Set.of(), AT, AccountStatus.ACTIVE, null, grant)));

        projection.on(new UserEvent.UserSuspendedEvent(
                "user-1", "user@joutio.dev", "s1",
                UserSuspensionReason.SPAM, null, "admin-1", AT, null), 7);

        User saved = captureSaved();
        assertThat(saved.premium()).isEqualTo(grant);
        assertThat(saved.premiumActive(AT.plusSeconds(60))).isFalse();
    }

    @Test
    void suspension_isSavedAtTheEventSequenceAndEmittedToGetUserSubscribers() {
        when(repository.findById("user-1")).thenReturn(Optional.of(activeUser()));

        projection.on(new UserEvent.UserSuspendedEvent(
                "user-1", "user@joutio.dev", "s1",
                UserSuspensionReason.HARASSMENT, "internal", "admin-1", AT, AT.plusSeconds(86_400)), 12);

        assertThat(captureSaved().version()).isEqualTo(12);
        ArgumentCaptor<Object> update = ArgumentCaptor.forClass(Object.class);
        verify(emitter).emit(eq(UserQuery.GetUserQuery.class), any(), update.capture());
        UserResponse user = (UserResponse) update.getValue();
        assertThat(user.version()).isEqualTo(12);
        assertThat(user.suspended(AT)).isTrue();
        assertThat(user.suspensionReason()).isEqualTo(UserSuspensionReason.HARASSMENT);
    }

    @Test
    void anInternalEvent_emitsTheWholeAccountAtItsSequence() {
        when(repository.findById("user-1")).thenReturn(Optional.of(activeUser()));

        projection.on(new UserEvent.UserBirthDateSetEvent("user-1", java.time.LocalDate.parse("1998-03-04"),
                "user-1", AT), 4);

        assertThat(captureSaved().version()).isEqualTo(4);
        ArgumentCaptor<Object> update = ArgumentCaptor.forClass(Object.class);
        verify(emitter).emit(eq(UserQuery.GetUserQuery.class), any(), update.capture());
        assertThat(((UserResponse) update.getValue()).version()).isEqualTo(4);
    }

    @Test
    void termsAcceptance_emitsTheWholeAccountToItsOwner() {
        when(repository.findById("user-1")).thenReturn(Optional.of(activeUser()));

        projection.on(new UserEvent.UserTermsAcceptedEvent("user-1", "2026-11-15", AT), 6);

        ArgumentCaptor<Object> update = ArgumentCaptor.forClass(Object.class);
        verify(emitter).emit(eq(UserQuery.GetAccountQuery.class), any(), update.capture());
        AccountResponse account = (AccountResponse) update.getValue();
        assertThat(account.version()).isEqualTo(6);
        assertThat(account.termsUpToDate()).isTrue();
        assertThat(account.termsVersion()).isEqualTo("2026-11-15");
        assertThat(account.email()).isEqualTo("user@joutio.dev");
    }

    @Test
    void accountDeletion_emitsNoPrivateAccountButTheDeletedStatusToTheBff() {
        when(repository.findById("user-1")).thenReturn(Optional.of(activeUser()));

        projection.on(new UserAccountDeletedEvent("user-1", "deletion-1", AT), 9);

        verify(emitter, never()).emit(eq(UserQuery.GetAccountQuery.class), any(), any(Object.class));
        ArgumentCaptor<Object> update = ArgumentCaptor.forClass(Object.class);
        verify(emitter).emit(eq(UserQuery.GetUserQuery.class), any(), update.capture());
        assertThat(((UserResponse) update.getValue()).deleted()).isTrue();
    }

    private User captureSaved() {
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(repository).save(captor.capture());
        return captor.getValue();
    }

    private static User activeUser() {
        return new User("user-1", "user@joutio.dev", Set.of(), AT);
    }
}
