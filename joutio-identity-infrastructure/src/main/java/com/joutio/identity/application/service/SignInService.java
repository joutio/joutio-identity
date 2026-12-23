package com.joutio.identity.application.service;

import com.joutio.identity.application.port.in.SignInUseCase;
import com.joutio.identity.application.port.out.SignInRepositoryPort;
import com.joutio.identity.application.port.out.UserRepositoryPort;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.identifier.SignInIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountPolicy;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.RequiredAction;
import com.joutio.identity.domain.model.SignIn;
import com.joutio.identity.domain.model.SignInChannel;
import com.joutio.identity.domain.model.SignInDecision;
import com.joutio.identity.domain.model.SignInOutcome;
import com.joutio.identity.domain.model.SignInRules;
import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.identity.domain.query.User;
import org.jmolecules.ddd.annotation.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * La connexion d'un joueur : {@link SignInRules} décide, la connexion en cours ({@link SignIn}) tient les actions
 * requises jusqu'à la dernière, puis le client reçoit sa session ou ses jetons. Une action faite est une commande du
 * compte ; la connexion attend sa projection, sur laquelle la délivrance du jeton se décide.
 */
@Service
@Component
public class SignInService implements SignInUseCase {

    private static final Logger logger = LoggerFactory.getLogger(SignInService.class);

    private final UserRepositoryPort users;
    private final SignInRepositoryPort signIns;
    private final AccountPolicy policy;
    private final ProjectedUserCommands accounts;
    private final Clock clock;

    public SignInService(UserRepositoryPort users,
                         SignInRepositoryPort signIns,
                         AccountPolicy policy,
                         ProjectedUserCommands accounts,
                         Clock clock) {
        this.users = users;
        this.signIns = signIns;
        this.policy = policy;
        this.accounts = accounts;
        this.clock = clock;
    }

    @Override
    public SignInResult start(UserIdentifier userId, SignInChannel channel) {
        Instant now = clock.instant();
        User user = user(userId);
        SignInDecision decision = SignInRules.decide(user.signInAccount(), policy, now);
        requireNotRefused(user, decision);
        if (decision.outcome() == SignInOutcome.GRANTED) {
            return granted(user);
        }
        signIns.deleteExpiredBefore(now);
        SignIn signIn = SignIn.start(new SignInIdentifier(UUID.randomUUID().toString()), userId, channel, decision.actions(), now);
        signIns.save(signIn);
        logger.info("Sign-in waiting for required actions: userId={}, actions={}", userId, decision.actions());
        return pending(user, signIn);
    }

    @Override
    public void requireAdmissible(UserIdentifier userId) {
        User user = user(userId);
        requireNotRefused(user, SignInRules.decide(user.signInAccount(), policy, clock.instant()));
    }

    @Override
    public SignInResult pending(SignInIdentifier signInId, SignInChannel channel) {
        SignIn signIn = current(signInId, channel);
        return pending(user(signIn.userId()), signIn);
    }

    @Override
    public SignInResult completeBirthDate(SignInIdentifier signInId, SignInChannel channel, LocalDate birthDate) {
        SignIn signIn = current(signInId, channel);
        accounts.send(new UserCommand.UpdateBirthDateCommand(signIn.userId(), birthDate, signIn.userId()),
                account -> birthDate.equals(account.birthDate()));
        return next(signIn.complete(RequiredAction.BIRTH_DATE));
    }

    @Override
    public SignInResult acceptTerms(SignInIdentifier signInId, SignInChannel channel, TermsVersion version) {
        SignIn signIn = current(signInId, channel);
        if (!version.equals(policy.termsVersion())) {
            throw new UserProblems.TermsVersionOutdatedProblem(signIn.userId(), policy.termsVersion());
        }
        accounts.send(new UserCommand.AcceptTermsCommand(signIn.userId(), version),
                account -> version.equals(account.termsVersion()));
        return next(signIn.complete(RequiredAction.TERMS));
    }

    /** La connexion après une action : achevée, elle disparaît et le joueur est admis. */
    private SignInResult next(SignIn signIn) {
        User user = user(signIn.userId());
        if (!signIn.completed()) {
            signIns.save(signIn);
            return pending(user, signIn);
        }
        signIns.deleteById(signIn.signInId());
        logger.info("Sign-in completed: userId={}", user.userId());
        return granted(user);
    }

    /** La connexion en cours de {@code channel}, ni expirée ni d'un autre client. */
    private SignIn current(SignInIdentifier signInId, SignInChannel channel) {
        return signIns.findById(signInId)
                .filter(signIn -> signIn.channel() == channel)
                .filter(signIn -> !signIn.expired(clock.instant()))
                .orElseThrow(() -> new UserProblems.SignInNotFoundProblem(signInId));
    }

    private User user(UserIdentifier userId) {
        return users.findById(userId).orElseThrow(() -> new UserProblems.UserNotFoundProblem(userId));
    }

    private static void requireNotRefused(User user, SignInDecision decision) {
        if (decision.outcome() != SignInOutcome.REFUSED) {
            return;
        }
        if (user.status() == AccountStatus.DELETED) {
            throw new UserProblems.UserDeletedProblem(user.userId());
        }
        logger.warn("Sign-in refused for suspended user: userId={}", user.userId());
        throw UserProblems.AccountSuspendedProblem.of(user);
    }

    private static SignInResult granted(User user) {
        return new SignInResult(SignInOutcome.GRANTED, user.userId(), user.email(), null, List.of(), null);
    }

    private SignInResult pending(User user, SignIn signIn) {
        TermsVersion termsVersion = null;
        if (signIn.pendingActions().contains(RequiredAction.TERMS)) {
            termsVersion = policy.termsVersion();
        }
        return new SignInResult(SignInOutcome.ACTIONS_REQUIRED, user.userId(), user.email(), signIn.signInId(),
                signIn.pendingActions(), termsVersion);
    }
}
