package com.joutio.identity.infrastructure.in.web;

import com.joutio.identity.domain.model.RequiredAction;
import com.joutio.identity.domain.model.SignInOutcome;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Une connexion mobile : accordée ({@code GRANTED}, avec ses jetons) ou en attente de ses actions requises
 * ({@code ACTIONS_REQUIRED}, avec la connexion en cours, ses actions dans l'ordre et la version des CGU à accepter).
 */
public record MobileSignInResponse(SignInOutcome status,
                                   String userId,
                                   String email,
                                   @Nullable String signInId,
                                   List<RequiredAction> actions,
                                   @Nullable String termsVersion,
                                   @Nullable Tokens tokens) {

    /**
     * Les jetons OAuth2, les mêmes que ceux du flux OIDC (mêmes claims JWT, même refresh token, même rotation) ;
     * seule la voie d'émission change (pas de navigateur).
     */
    public record Tokens(String accessToken, String refreshToken, String tokenType, long expiresIn) {
    }
}
