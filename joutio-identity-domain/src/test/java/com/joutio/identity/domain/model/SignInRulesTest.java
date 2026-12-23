package com.joutio.identity.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SignInRulesTest {

    private static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");
    private static final Instant REQUIRED_SINCE = Instant.parse("2026-06-01T00:00:00Z");
    private static final TermsVersion TERMS = new TermsVersion("2026-12");
    private static final AccountPolicy POLICY = new AccountPolicy(REQUIRED_SINCE, TERMS);

    @Test
    void aRecentAccountWithoutBirthDateNorTerms_mustDoBothInOrder() {
        SignInDecision decision = SignInRules.decide(account(NOW.minusSeconds(60), null, null), POLICY, NOW);

        assertEquals(SignInDecision.actionsRequired(List.of(RequiredAction.BIRTH_DATE, RequiredAction.TERMS)), decision);
    }

    @Test
    void anAccountCreatedBeforeTheRule_isNotAskedItsBirthDate() {
        SignInDecision decision =
                SignInRules.decide(account(REQUIRED_SINCE.minusSeconds(1), null, TERMS), POLICY, NOW);

        assertEquals(SignInDecision.granted(), decision);
    }

    @Test
    void newTerms_reopenTheTermsForAValidatedAccount() {
        SignInDecision decision = SignInRules.decide(
                account(NOW.minusSeconds(60), LocalDate.of(2000, 1, 1), new TermsVersion("2026-06")), POLICY, NOW);

        assertEquals(List.of(RequiredAction.TERMS), decision.actions());
    }

    @Test
    void withoutAPolicy_nothingIsRequired() {
        SignInDecision decision =
                SignInRules.decide(account(NOW, null, null), new AccountPolicy(null, null), NOW);

        assertEquals(SignInDecision.granted(), decision);
    }

    @Test
    void aSuspendedAccount_isRefusedBeforeAnyAction() {
        SignInAccount suspended = new SignInAccount(AccountStatus.SUSPENDED, NOW.plusSeconds(3600), NOW, null, null);

        assertEquals(SignInDecision.refused(), SignInRules.decide(suspended, POLICY, NOW));
    }

    @Test
    void anExpiredSuspension_noLongerRefuses() {
        SignInAccount suspended = new SignInAccount(
                AccountStatus.SUSPENDED, NOW.minusSeconds(1), REQUIRED_SINCE.minusSeconds(1), null, TERMS);

        assertEquals(SignInDecision.granted(), SignInRules.decide(suspended, POLICY, NOW));
    }

    @Test
    void aDeletedAccount_isRefused() {
        SignInAccount deleted = new SignInAccount(AccountStatus.DELETED, null, NOW, null, null);

        assertEquals(SignInDecision.refused(), SignInRules.decide(deleted, POLICY, NOW));
    }

    private static SignInAccount account(Instant createdAt, LocalDate birthDate, TermsVersion accepted) {
        return new SignInAccount(AccountStatus.ACTIVE, null, createdAt, birthDate, accepted);
    }
}
