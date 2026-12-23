package com.joutio.identity.application.port.in;

import com.joutio.identity.domain.identifier.SignInIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.RequiredAction;
import com.joutio.identity.domain.model.SignInChannel;
import com.joutio.identity.domain.model.SignInOutcome;
import com.joutio.identity.domain.model.TermsVersion;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;

/**
 * Port entrant - La connexion d'un joueur, une fois son identité prouvée (code ou jeton social) : refusée, accordée,
 * ou en attente de ses actions requises ({@code SignInRules}).
 */
@PrimaryPort
public interface SignInUseCase {

    /**
     * La connexion du joueur {@code userId} depuis {@code channel}.
     *
     * @throws com.joutio.identity.domain.exception.UserProblems.AccountSuspendedProblem compte suspendu
     */
    SignInResult start(UserIdentifier userId, SignInChannel channel);

    /** Un outil technique n'a pas le parcours joueur : seul le refus d'un compte suspendu ou supprimé compte. */
    void requireAdmissible(UserIdentifier userId);

    /** Où en est une connexion en cours de {@code channel}. */
    SignInResult pending(SignInIdentifier signInId, SignInChannel channel);

    /** La date de naissance renseignée ({@link RequiredAction#BIRTH_DATE}) ; 15 ans minimum, jugés par le compte. */
    SignInResult completeBirthDate(SignInIdentifier signInId, SignInChannel channel, LocalDate birthDate);

    /** Les CGU acceptées ({@link RequiredAction#TERMS}) : seulement la version en vigueur. */
    SignInResult acceptTerms(SignInIdentifier signInId, SignInChannel channel, TermsVersion version);

    /**
     * L'issue d'une connexion : {@link SignInOutcome#GRANTED} (le client reçoit sa session ou ses jetons) ou
     * {@link SignInOutcome#ACTIONS_REQUIRED} (avec la connexion en cours et ses actions, dans l'ordre).
     *
     * @param termsVersion la version des CGU à accepter, quand {@link RequiredAction#TERMS} en fait partie
     */
    record SignInResult(SignInOutcome outcome,
                        UserIdentifier userId,
                        EmailAddress email,
                        @Nullable SignInIdentifier signInId,
                        List<RequiredAction> actions,
                        @Nullable TermsVersion termsVersion) {

        public SignInResult {
            actions = List.copyOf(actions);
        }

        public boolean granted() {
            return outcome == SignInOutcome.GRANTED;
        }
    }
}
