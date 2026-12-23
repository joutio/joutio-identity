package com.joutio.identity.infrastructure.out.persistence.mapper;

import org.jspecify.annotations.Nullable;
import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.query.AdminUser;
import com.joutio.identity.domain.query.User;
import com.joutio.identity.domain.query.UserPremium;
import com.joutio.identity.domain.query.UserSuspension;
import com.joutio.identity.infrastructure.out.persistence.entity.UserJpaEntity;
import com.joutio.identity.infrastructure.out.persistence.entity.UserPremiumJpaEntity;
import com.joutio.identity.infrastructure.out.persistence.entity.UserSuspensionJpaEntity;
import com.joutio.microservice.core.domain.constant.JoutioConstants;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** {@link User} et {@link AdminUser} ↔ ligne {@code user_entry} et ses historiques. */
public final class UserJpaEntityMapper {

    private UserJpaEntityMapper() {
    }

    public static User toDomain(UserJpaEntity entity) {
        List<UserSuspension> suspensions = entity.getSuspensions().stream()
                .map(UserJpaEntityMapper::toSuspension)
                .sorted(Comparator.comparing(UserSuspension::suspendedAt))
                .toList();
        List<UserPremium> premiums = entity.getPremiums().stream()
                .map(UserJpaEntityMapper::toPremium)
                .sorted(Comparator.comparing(UserPremium::grantedAt))
                .toList();
        return User.builder()
                .userId(new UserIdentifier(entity.getUserId()))
                .email(new EmailAddress(entity.getEmail()))
                .linkedSocialAccounts(entity.getLinkedSocialAccounts())
                .createdAt(entity.getCreatedAt())
                .status(AccountStatus.valueOf(entity.getStatus()))
                .suspensions(suspensions)
                .premiums(premiums)
                .birthDate(entity.getBirthDate())
                .termsVersion(termsVersion(entity.getTermsVersion()))
                .staff(entity.isStaff())
                .termsAcceptedAt(entity.getTermsAcceptedAt())
                .version(entity.getVersion())
                .build();
    }

    public static AdminUser toAdminUser(UserJpaEntity entity) {
        boolean protectedAccount = JoutioConstants.SYSTEM_USER_ID.equals(entity.getUserId());
        return new AdminUser(
                new UserIdentifier(entity.getUserId()),
                new EmailAddress(entity.getEmail()),
                AccountStatus.valueOf(entity.getStatus()),
                entity.getSuspendedUntil(),
                entity.getCreatedAt(),
                protectedAccount,
                entity.getOpenReports(),
                entity.getTotalReports(),
                entity.getLastReportedAt());
    }

    /**
     * Écrit le compte sur {@code entity} : les lignes d'historique existantes sont mises à jour en place (une ligne
     * remplacée par une autre de même clé échouerait au flush), ses compteurs de signalements restent ceux de la ligne.
     */
    public static void write(User user, UserJpaEntity entity) {
        entity.setUserId(user.userId().value());
        entity.setEmail(user.email().value());
        entity.setLinkedSocialAccounts(new HashSet<>(user.linkedSocialAccounts()));
        entity.setCreatedAt(user.createdAt());
        entity.setStatus(user.status().name());
        entity.setSuspendedUntil(user.suspendedUntil());
        writeSuspensions(user.suspensions(), entity);
        writePremiums(user.premiums(), entity);
        entity.setBirthDate(user.birthDate());
        entity.setTermsVersion(text(user.termsVersion()));
        entity.setStaff(user.staff());
        entity.setTermsAcceptedAt(user.termsAcceptedAt());
        entity.setVersion(user.version());
    }

    private static UserSuspension toSuspension(UserSuspensionJpaEntity row) {
        UserIdentifier reinstatedBy = null;
        if (row.getReinstatedBy() != null) {
            reinstatedBy = new UserIdentifier(row.getReinstatedBy());
        }
        return new UserSuspension(
                new UserSuspensionIdentifier(row.getSuspensionId()),
                row.getReason(),
                note(row.getNote()),
                new UserIdentifier(row.getSuspendedBy()),
                row.getSuspendedAt(),
                row.getSuspendedUntil(),
                row.getReinstatedAt(),
                reinstatedBy,
                row.getReinstatementReason(),
                note(row.getReinstatementNote()));
    }

    private static UserPremium toPremium(UserPremiumJpaEntity row) {
        UserIdentifier revokedBy = null;
        if (row.getRevokedBy() != null) {
            revokedBy = new UserIdentifier(row.getRevokedBy());
        }
        return new UserPremium(
                new UserPremiumIdentifier(row.getPremiumId()),
                row.getSource(),
                row.getPremiumUntil(),
                new UserIdentifier(row.getGrantedBy()),
                row.getGrantedAt(),
                row.getRevokedAt(),
                revokedBy,
                note(row.getRevocationNote()));
    }

    private static void writeSuspensions(List<UserSuspension> suspensions, UserJpaEntity entity) {
        Map<String, UserSuspensionJpaEntity> rows = entity.getSuspensions().stream()
                .collect(Collectors.toMap(UserSuspensionJpaEntity::getSuspensionId, Function.identity()));
        entity.getSuspensions().clear();
        for (UserSuspension suspension : suspensions) {
            UserSuspensionJpaEntity row = rows.getOrDefault(suspension.suspensionId().value(),
                    new UserSuspensionJpaEntity());
            row.setSuspensionId(suspension.suspensionId().value());
            row.setReason(suspension.reason());
            row.setNote(text(suspension.note()));
            row.setSuspendedBy(suspension.suspendedBy().value());
            row.setSuspendedAt(suspension.suspendedAt());
            row.setSuspendedUntil(suspension.suspendedUntil());
            row.setReinstatedAt(suspension.reinstatedAt());
            if (suspension.reinstatedBy() == null) {
                row.setReinstatedBy(null);
            } else {
                row.setReinstatedBy(suspension.reinstatedBy().value());
            }
            row.setReinstatementReason(suspension.reinstatementReason());
            row.setReinstatementNote(text(suspension.reinstatementNote()));
            entity.getSuspensions().add(row);
        }
    }

    private static void writePremiums(List<UserPremium> premiums, UserJpaEntity entity) {
        Map<String, UserPremiumJpaEntity> rows = entity.getPremiums().stream()
                .collect(Collectors.toMap(UserPremiumJpaEntity::getPremiumId, Function.identity()));
        entity.getPremiums().clear();
        for (UserPremium premium : premiums) {
            UserPremiumJpaEntity row = rows.getOrDefault(premium.premiumId().value(), new UserPremiumJpaEntity());
            row.setPremiumId(premium.premiumId().value());
            row.setSource(premium.source());
            row.setPremiumUntil(premium.premiumUntil());
            row.setGrantedBy(premium.grantedBy().value());
            row.setGrantedAt(premium.grantedAt());
            row.setRevokedAt(premium.revokedAt());
            if (premium.revokedBy() == null) {
                row.setRevokedBy(null);
            } else {
                row.setRevokedBy(premium.revokedBy().value());
            }
            row.setRevocationNote(text(premium.revocationNote()));
            entity.getPremiums().add(row);
        }
    }

    private static @Nullable ModerationNote note(@Nullable String value) {
        if (value == null) {
            return null;
        }
        return new ModerationNote(value);
    }

    private static @Nullable TermsVersion termsVersion(@Nullable String value) {
        if (value == null) {
            return null;
        }
        return new TermsVersion(value);
    }

    private static @Nullable String text(@Nullable ModerationNote note) {
        if (note == null) {
            return null;
        }
        return note.value();
    }

    private static @Nullable String text(@Nullable TermsVersion version) {
        if (version == null) {
            return null;
        }
        return version.value();
    }
}
