package com.joutio.identity.domain.model;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Ce que les autres joueurs voient du compte ({@code UserStatusAggregate}, ressource {@code user-status}) : suspendu ou
 * non, Premium ou non. Les échéances laissent le lecteur juger à son heure ; jamais le motif de la suspension ni
 * l'origine du droit. Un compte supprimé n'a plus de statut.
 *
 * @param status         {@code ACTIVE} ou {@code SUSPENDED} (une suspension échue vaut actif à la lecture)
 * @param suspendedUntil échéance de la suspension en cours ({@code null} : définitive, ou aucune)
 * @param premium        un droit Premium est accordé
 * @param premiumUntil   échéance de ce droit, {@code null} : sans échéance ou aucun droit
 * @param version        séquence de l'événement qui porte cet état
 */
public record UserStatus(
        String userId,
        AccountStatus status,
        @Nullable Instant suspendedUntil,
        boolean premium,
        @Nullable Instant premiumUntil,
        long version
) {

    /** Le statut d'un compte qui vient de s'inscrire : actif, sans Premium. */
    public static UserStatus registered(String userId) {
        return new UserStatus(userId, AccountStatus.ACTIVE, null, false, null, 0);
    }

    public UserStatus suspended(@Nullable Instant until) {
        return new UserStatus(userId, AccountStatus.SUSPENDED, until, premium, premiumUntil, version);
    }

    public UserStatus reinstated() {
        return new UserStatus(userId, AccountStatus.ACTIVE, null, premium, premiumUntil, version);
    }

    public UserStatus withPremium(boolean granted, @Nullable Instant until) {
        return new UserStatus(userId, status, suspendedUntil, granted, granted ? until : null, version);
    }

    /** Le même statut, à {@code nextVersion}. */
    public UserStatus at(long nextVersion) {
        return new UserStatus(userId, status, suspendedUntil, premium, premiumUntil, nextVersion);
    }
}
