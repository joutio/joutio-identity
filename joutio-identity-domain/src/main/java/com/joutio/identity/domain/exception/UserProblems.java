package com.joutio.identity.domain.exception;

import com.joutio.identity.domain.identifier.SignInIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.BirthDateRules;
import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.identity.domain.model.UserSuspensionReason;
import com.joutio.identity.domain.query.User;
import com.joutio.identity.domain.query.UserSuspension;
import com.joutio.microservice.core.domain.exception.BaseProblem;
import com.joutio.microservice.core.domain.exception.ProblemCategory;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Map;

/** Problèmes du compte : authentification, inscription, date de naissance, CGU, Premium, suspension. */
public interface UserProblems {

    String UNKNOWN_USER = "UNKNOWN";

    class UserNotFoundProblem extends UserProblem {
        public UserNotFoundProblem(UserIdentifier userId) {
            super(userId.value(), "urn:joutio:user:notFound", ProblemCategory.BUSINESS_RESOURCE_MISSING,
                    "User not found", "The user " + userId + " was not found");
        }
    }

    class UserAlreadyExistsProblem extends UserProblem {
        public UserAlreadyExistsProblem(UserIdentifier userId, String email) {
            super(userId.value(), "urn:joutio:user:alreadyExists", ProblemCategory.BUSINESS_INVALID_COMMAND,
                    "User already exists", "A user with email " + email + " already exists");
        }
    }

    class InvalidEmailFormatProblem extends BaseProblem {
        public InvalidEmailFormatProblem(@Nullable String email) {
            super("urn:joutio:user:invalidEmailFormat", ProblemCategory.VALIDATION,
                    "Invalid email format", "The email " + email + " has an invalid format", Map.of());
        }
    }

    /** Le fournisseur social n'a transmis aucun email : le compte Joutio ne peut pas être résolu. */
    class SocialEmailMissingProblem extends UserProblem {
        public SocialEmailMissingProblem() {
            super(UNKNOWN_USER, "urn:joutio:user:missingSocialEmail", ProblemCategory.VALIDATION,
                    "Missing social email", "An email is required for social login");
        }
    }

    class InvalidLoginCodeProblem extends UserProblem {
        public InvalidLoginCodeProblem(String email) {
            super(UNKNOWN_USER, "urn:joutio:auth:invalidLoginCode", ProblemCategory.BUSINESS_INVALID_COMMAND,
                    "Invalid login code", "The login code is invalid, expired or already used",
                    Map.of("email", email));
        }
    }

    class InvalidAccountDeletionCodeProblem extends UserProblem {
        public InvalidAccountDeletionCodeProblem(String email) {
            super(UNKNOWN_USER, "urn:joutio:account:invalidDeletionCode", ProblemCategory.BUSINESS_INVALID_COMMAND,
                    "Invalid deletion code", "The account deletion code is invalid, expired or already used",
                    Map.of("email", email));
        }
    }

    /** Le compte système (bot, admin) ne se suspend, ne se supprime ni ne se modifie. */
    class SystemAccountProtectedProblem extends UserProblem {
        public SystemAccountProtectedProblem(UserIdentifier userId) {
            super(userId.value(), "urn:joutio:identity:systemAccountProtected", ProblemCategory.PERMISSION,
                    "Protected account", "The system account cannot be changed this way");
        }
    }

    /** Le compte est supprimé : plus rien ne s'y applique. */
    class UserDeletedProblem extends UserProblem {
        public UserDeletedProblem(UserIdentifier userId) {
            super(userId.value(), "urn:joutio:identity:userDeleted", ProblemCategory.BUSINESS_INVALID_COMMAND,
                    "User deleted", "The account is deleted");
        }
    }

    class InvalidBirthDateProblem extends UserProblem {
        public InvalidBirthDateProblem(UserIdentifier userId, String detail) {
            super(userId.value(), "urn:joutio:identity:invalidBirthDate", ProblemCategory.VALIDATION,
                    "Invalid birth date", detail);
        }
    }

    class UnderageProblem extends UserProblem {
        public UnderageProblem(UserIdentifier userId) {
            super(userId.value(), "urn:joutio:identity:underage", ProblemCategory.BUSINESS_INVALID_COMMAND,
                    "Underage", "Joutio is restricted to players aged " + BirthDateRules.MIN_AGE + " and over",
                    Map.of("minAge", BirthDateRules.MIN_AGE));
        }
    }

    /** La version des CGU acceptée n'est plus celle en vigueur : le joueur relit les CGU. */
    class TermsVersionOutdatedProblem extends UserProblem {
        public TermsVersionOutdatedProblem(UserIdentifier userId, @Nullable TermsVersion current) {
            super(userId.value(), "urn:joutio:identity:termsVersionOutdated", ProblemCategory.BUSINESS_INVALID_COMMAND,
                    "Terms version outdated", "The accepted terms version is not the one in force",
                    Map.of("termsVersion", current == null ? "" : current.value()));
        }
    }

    /** Connexion en cours inconnue, expirée, ou d'un autre client : le joueur se reconnecte. */
    class SignInNotFoundProblem extends BaseProblem {
        public SignInNotFoundProblem(SignInIdentifier signInId) {
            super("urn:joutio:identity:signInNotFound", ProblemCategory.BUSINESS_RESOURCE_MISSING,
                    "Sign-in not found", "The sign-in is unknown or expired: sign in again",
                    Map.of("signInId", signInId.value()));
        }
    }

    /** Version des CGU vide ou de plus de {@code TermsVersion.MAX_LENGTH} caractères. */
    class InvalidTermsVersionProblem extends BaseProblem {
        public InvalidTermsVersionProblem() {
            super("urn:joutio:identity:invalidTermsVersion", ProblemCategory.VALIDATION,
                    "Invalid terms version", "The terms version is empty or too long", Map.of());
        }
    }



    class AlreadySuspendedProblem extends UserProblem {
        public AlreadySuspendedProblem(UserIdentifier userId) {
            super(userId.value(), "urn:joutio:identity:accountAlreadySuspended",
                    ProblemCategory.BUSINESS_INVALID_COMMAND, "Account already suspended",
                    "The account is already suspended");
        }
    }

    class PremiumAlreadyActiveProblem extends UserProblem {
        public PremiumAlreadyActiveProblem(UserIdentifier userId) {
            super(userId.value(), "urn:joutio:identity:premiumAlreadyActive",
                    ProblemCategory.BUSINESS_INVALID_COMMAND, "Premium already active",
                    "A premium right is already active: revoke it before granting another one");
        }
    }

    /** Authentification refusée à un compte suspendu ; {@code reason} : code du motif, jamais la note interne. */
    class AccountSuspendedProblem extends UserProblem {
        public AccountSuspendedProblem(UserIdentifier userId,
                                       @Nullable Instant suspendedUntil,
                                       @Nullable UserSuspensionReason reason) {
            super(userId.value(), "urn:joutio:identity:accountSuspended", ProblemCategory.PERMISSION,
                    "Account suspended", "The account is suspended and cannot authenticate",
                    Map.of("suspendedUntil", suspendedUntil == null ? "" : suspendedUntil.toString(),
                            "reason", reason == null ? "" : reason.name()));
        }

        /** Le refus du compte {@code user}, avec l'échéance et le motif de sa suspension. */
        public static AccountSuspendedProblem of(User user) {
            UserSuspension suspension = user.currentSuspension();
            if (suspension == null) {
                return new AccountSuspendedProblem(user.userId(), null, null);
            }
            return new AccountSuspendedProblem(user.userId(), suspension.suspendedUntil(), suspension.reason());
        }
    }
}
