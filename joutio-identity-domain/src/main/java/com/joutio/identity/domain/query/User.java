package com.joutio.identity.domain.query;

import com.joutio.identity.domain.model.SignInAccount;
import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.AccountStatusRules;
import com.joutio.identity.domain.model.PremiumRules;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.model.SocialProvider;
import lombok.Builder;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Le compte complet, construit par {@code UserProjection} depuis les {@link UserEvent} : historique des suspensions et
 * des droits Premium, notes internes et auteurs compris. Lu par la console ({@code AdminUserDetail}) ; le joueur en
 * reçoit sa part ({@link UserAccount}), les autres joueurs le statut public ({@link UserStatus}). Un compte supprimé reste servi, anonymisé,
 * au statut {@link AccountStatus#DELETED}. Les règles qui dépendent de l'heure (suspension échue, Premium effectif) se
 * jugent à la lecture.
 *
 * @param staff   administrateur de Joutio ({@code UserStaffGrantedEvent}) : donne {@code ROLE_ADMIN} au jeton
 * @param version séquence du dernier événement appliqué
 */
@QueryModel
@Builder(toBuilder = true)
public record User(
        UserIdentifier userId,
        EmailAddress email,
        Set<SocialProvider> linkedSocialAccounts,
        Instant createdAt,
        AccountStatus status,
        List<UserSuspension> suspensions,
        List<UserPremium> premiums,
        @Nullable LocalDate birthDate,
        @Nullable TermsVersion termsVersion,
        @Nullable Instant termsAcceptedAt,
        boolean staff,
        long version
) {

    public User {
        linkedSocialAccounts = Set.copyOf(linkedSocialAccounts);
        suspensions = List.copyOf(suspensions);
        premiums = List.copyOf(premiums);
    }

    /** Le compte qui vient de s'inscrire. */
    public static User registered(UserEvent.UserRegisteredEvent event, long sequence) {
        Set<SocialProvider> providers = new HashSet<>();
        if (event.provider() != null) {
            providers.add(event.provider());
        }
        return User.builder()
                .userId(event.userId())
                .email(event.email())
                .linkedSocialAccounts(providers)
                .createdAt(event.createdAt())
                .status(AccountStatus.ACTIVE)
                .suspensions(List.of())
                .premiums(List.of())
                .version(sequence)
                .build();
    }

    /** Le compte après {@code event}, à la version {@code sequence}. */
    public User apply(UserEvent event, long sequence) {
        User changed = switch (event) {
            case UserEvent.UserRegisteredEvent registered -> registered(registered, sequence);
            case UserEvent.SocialProviderLinkedEvent linked -> withProvider(linked.provider());
            case UserEvent.UserSuspendedEvent suspended -> suspended(suspended);
            case UserEvent.UserReinstatedEvent reinstated -> reinstated(reinstated);
            case UserEvent.UserPremiumGrantedEvent granted -> granted(granted);
            case UserEvent.UserPremiumRevokedEvent revoked -> revoked(revoked);
            case UserEvent.UserPremiumExpiredEvent ignored -> this;
            case UserEvent.UserStaffGrantedEvent ignored -> toBuilder().staff(true).build();
            case UserEvent.UserStaffRevokedEvent ignored -> toBuilder().staff(false).build();
            case UserEvent.UserBirthDateUpdatedEvent updated -> toBuilder().birthDate(updated.birthDate()).build();
            case UserEvent.UserTermsAcceptedEvent accepted -> toBuilder()
                    .termsVersion(accepted.version())
                    .termsAcceptedAt(accepted.acceptedAt())
                    .build();
            case UserEvent.UserAccountDeletedEvent ignored -> deleted();
        };
        return changed.toBuilder().version(sequence).build();
    }

    /** La suspension en cours ou la dernière levée ; {@code null} sans suspension ou une fois réintégré. */
    public @Nullable UserSuspension currentSuspension() {
        if (status != AccountStatus.SUSPENDED || suspensions.isEmpty()) {
            return null;
        }
        return suspensions.getLast();
    }

    /** Le dernier droit accordé et non retiré, échu ou non ; {@code null} sinon. */
    public @Nullable UserPremium currentPremium() {
        if (premiums.isEmpty() || premiums.getLast().revokedAt() != null) {
            return null;
        }
        return premiums.getLast();
    }

    /** Droit Premium effectif : accordé, non retiré ni échu, compte ni suspendu ni supprimé. */
    public boolean premiumActive(Instant now) {
        UserPremium premium = currentPremium();
        PremiumSource source = null;
        Instant until = null;
        if (premium != null) {
            source = premium.source();
            until = premium.premiumUntil();
        }
        return PremiumRules.isEffective(status, suspendedUntil(), source, until, now);
    }

    /** Ce que la connexion regarde du compte ({@code SignInRules}). */
    public SignInAccount signInAccount() {
        return new SignInAccount(status, suspendedUntil(), createdAt, birthDate, termsVersion);
    }

    /** Suspension effective : une suspension temporaire échue ne compte plus. */
    public boolean suspended(Instant now) {
        return AccountStatusRules.isSuspended(status, suspendedUntil(), now);
    }

    public @Nullable Instant suspendedUntil() {
        UserSuspension suspension = currentSuspension();
        if (suspension == null) {
            return null;
        }
        return suspension.suspendedUntil();
    }

    /** E-mail d'un compte supprimé, qui libère l'adresse réelle. */
    public static EmailAddress deletedEmail(UserIdentifier userId) {
        return new EmailAddress("deleted-" + userId.value() + "@invalid.local");
    }

    private User withProvider(SocialProvider provider) {
        Set<SocialProvider> providers = new HashSet<>(linkedSocialAccounts);
        providers.add(provider);
        return toBuilder().linkedSocialAccounts(providers).build();
    }

    private User suspended(UserEvent.UserSuspendedEvent event) {
        UserSuspension next = new UserSuspension(
                event.suspensionId(),
                event.reason(),
                event.note(),
                event.suspendedBy(),
                event.suspendedAt(),
                event.suspendedUntil(),
                null,
                null,
                null,
                null);
        return toBuilder().status(AccountStatus.SUSPENDED).suspensions(append(suspensions, next)).build();
    }

    private User reinstated(UserEvent.UserReinstatedEvent event) {
        List<UserSuspension> next = suspensions.stream()
                .map(suspension -> {
                    if (!suspension.suspensionId().equals(event.suspensionId())) {
                        return suspension;
                    }
                    return suspension.reinstated(event.reinstatedAt(), event.reinstatedBy(), event.reason(),
                            event.note());
                })
                .toList();
        return toBuilder().status(AccountStatus.ACTIVE).suspensions(next).build();
    }

    private User granted(UserEvent.UserPremiumGrantedEvent event) {
        UserPremium granted = new UserPremium(event.premiumId(), event.source(), event.premiumUntil(),
                event.grantedBy(), event.grantedAt(), null, null, null);
        return toBuilder().premiums(append(premiums, granted)).build();
    }

    private User revoked(UserEvent.UserPremiumRevokedEvent event) {
        List<UserPremium> next = premiums.stream()
                .map(premium -> {
                    if (!premium.premiumId().equals(event.premiumId())) {
                        return premium;
                    }
                    return premium.revoked(event.revokedAt(), event.revokedBy(), event.note());
                })
                .toList();
        return toBuilder().premiums(next).build();
    }

    private static <T> List<T> append(List<T> items, T item) {
        List<T> next = new ArrayList<>(items);
        next.add(item);
        return next;
    }

    /** Anonymisé : sans provider, historique, date de naissance ni CGU. */
    private User deleted() {
        return new User(userId, deletedEmail(userId), Set.of(), createdAt, AccountStatus.DELETED, List.of(),
                List.of(), null, null, null, false, version);
    }
}
