package com.joutio.identity.infrastructure.in.web;

import com.joutio.identity.domain.model.RequiredAction;
import com.joutio.identity.domain.model.SignInOutcome;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Une connexion web : accordée ({@code GRANTED}, la session interactive est portée par le cookie {@code AUTH_TX})
 * ou en attente de ses actions requises ({@code ACTIONS_REQUIRED}, sans session, avec la connexion en cours, ses
 * actions dans l'ordre et la version des CGU à accepter).
 */
public record WebSignInResponse(SignInOutcome status,
                                String userId,
                                String email,
                                @Nullable String signInId,
                                List<RequiredAction> actions,
                                @Nullable String termsVersion) {
}
