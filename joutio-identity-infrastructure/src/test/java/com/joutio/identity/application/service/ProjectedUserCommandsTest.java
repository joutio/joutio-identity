package com.joutio.identity.application.service;

import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.identity.domain.query.UserQuery;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.DefaultSubscriptionQueryResult;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SuppressWarnings("unchecked")
class ProjectedUserCommandsTest {

    private static final UserIdentifier USER = new UserIdentifier("user-1");
    private static final TermsVersion TERMS = new TermsVersion("2026-12");
    private static final UserCommand.AcceptTermsCommand ACCEPT = new UserCommand.AcceptTermsCommand(USER, TERMS);

    private final CommandGateway commands = mock(CommandGateway.class);
    private final QueryGateway queries = mock(QueryGateway.class);
    private static final Duration TIMEOUT = Duration.ofMillis(300);

    private final ProjectedUserCommands accounts = new ProjectedUserCommands(commands, queries, TIMEOUT);
    private final Sinks.Many<UserAccount> updates = Sinks.many().unicast().onBackpressureBuffer();
    private final AtomicBoolean cancelled = new AtomicBoolean();

    ProjectedUserCommandsTest() {
        when(queries.subscriptionQuery(eq(new UserQuery.GetUserQuery(USER)), any(ResponseType.class), any(ResponseType.class)))
                .thenAnswer(_ -> new DefaultSubscriptionQueryResult<>(Mono.just(account(null)), updates.asFlux(),
                        () -> cancelled.compareAndSet(false, true)));
    }

    @Test
    void subscribesBeforeSending_thenWaitsForTheProjectedAccount() throws Exception {
        CompletableFuture<Void> sent = CompletableFuture.runAsync(
                () -> accounts.send(ACCEPT, account -> TERMS.equals(account.termsVersion())));

        InOrder order = inOrder(queries, commands);
        Thread.sleep(100);
        assertThat(sent).isNotDone();
        order.verify(queries).subscriptionQuery(eq(new UserQuery.GetUserQuery(USER)), any(ResponseType.class), any(ResponseType.class));
        order.verify(commands).sendAndWait(ACCEPT);

        updates.tryEmitNext(account(TERMS));
        sent.get(1, TimeUnit.SECONDS);
        assertThat(cancelled).isTrue();
    }

    @Test
    void anAlreadyProjectedAccount_returnsAtOnce() {
        accounts.send(ACCEPT, _ -> true);

        assertThat(cancelled).isTrue();
    }

    @Test
    void aRefusedCommand_propagates_andClosesTheSubscription() {
        doThrow(new CommandExecutionException("refused", null)).when(commands).sendAndWait(ACCEPT);

        assertThatThrownBy(() -> accounts.send(ACCEPT, _ -> true)).isInstanceOf(CommandExecutionException.class);
        assertThat(cancelled).isTrue();
    }

    @Test
    void aLateProjection_givesUpAfterTheTimeout() {
        long start = System.nanoTime();

        accounts.send(ACCEPT, account -> TERMS.equals(account.termsVersion()));

        assertThat(Duration.ofNanos(System.nanoTime() - start)).isGreaterThanOrEqualTo(TIMEOUT);
        assertThat(cancelled).isTrue();
    }

    private static UserAccount account(TermsVersion accepted) {
        return new UserAccount(USER, new EmailAddress("user@joutio.dev"), Set.of(), Instant.EPOCH, AccountStatus.ACTIVE,
                null, null, null, accepted, null, 0);
    }
}
