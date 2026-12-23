package com.joutio.identity.application.service;

import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.identity.domain.query.UserQuery;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.axonframework.queryhandling.SubscriptionQueryResult;
import org.jmolecules.ddd.annotation.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.function.Predicate;

/**
 * Envoie une commande du compte et rend la main une fois que {@code user-projection} l'a reflétée.
 *
 * <p>Le jeton se décide sur le read model du compte, écrit après la commande par {@code user-projection}, possiblement
 * sur un autre pod. Pour lire ses propres écritures, on suit le pattern d'Axon : l'abonnement à
 * {@link UserQuery.GetUserQuery} s'ouvre avant la commande, puis on attend la première valeur, initiale ou poussée par
 * la projection, qui reflète la commande. Au-delà de {@link #TIMEOUT}, la suite lit le compte tel qu'il est
 * (journalisé).</p>
 */
@Service
@Component
public class ProjectedUserCommands {

    private static final Logger logger = LoggerFactory.getLogger(ProjectedUserCommands.class);

    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final CommandGateway commands;
    private final QueryGateway queries;
    private final Duration timeout;

    @Autowired
    public ProjectedUserCommands(CommandGateway commands, QueryGateway queries) {
        this(commands, queries, TIMEOUT);
    }

    ProjectedUserCommands(CommandGateway commands, QueryGateway queries, Duration timeout) {
        this.commands = commands;
        this.queries = queries;
        this.timeout = timeout;
    }

    /**
     * Envoie {@code command} et attend le compte qui vérifie {@code reflected}. Un refus de la commande remonte tel
     * quel ({@code CommandExecutionException}).
     */
    public void send(UserCommand command, Predicate<UserAccount> reflected) {
        SubscriptionQueryResult<UserAccount, UserAccount> account = queries.subscriptionQuery(
                new UserQuery.GetUserQuery(command.userId()),
                ResponseTypes.instanceOf(UserAccount.class),
                ResponseTypes.instanceOf(UserAccount.class));
        try {
            commands.sendAndWait(command);
            account.initialResult()
                    .concatWith(account.updates())
                    .filter(reflected)
                    .next()
                    .timeout(timeout, Mono.fromRunnable(() -> logger.warn(
                            "Compte {} non projeté après {} : la suite le lira tel quel", command.userId(), timeout)))
                    .block();
        } finally {
            account.cancel();
        }
    }
}
