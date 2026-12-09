package com.joutio.identity.application.service;

import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.port.in.UserCommandUseCase;
import com.joutio.identity.domain.port.out.EmailClaimPort;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/**
 * Commandes du compte. L'inscription réserve d'abord l'email (unicité ensembliste, hors de l'agrégat), puis envoie la
 * commande ; la réservation est rendue si la commande échoue.
 */
@Service
@Component
public class UserCommandService implements UserCommandUseCase {

    private final CommandGateway commands;
    private final EmailClaimPort emailClaims;

    public UserCommandService(CommandGateway commands, EmailClaimPort emailClaims) {
        this.commands = commands;
        this.emailClaims = emailClaims;
    }

    @Override
    public CompletableFuture<Void> register(UserCommand.RegisterUserCommand command) {
        boolean claimed = emailClaims.claim(command.email(), command.userId());
        if (!claimed) {
            return CompletableFuture.failedFuture(
                    new UserProblems.UserAlreadyExistsProblem(command.userId(), command.email().value()));
        }
        CompletableFuture<Object> sent = commands.send(command);
        return sent.whenComplete((result, error) -> {
            if (error != null) {
                emailClaims.release(command.email(), command.userId());
            }
        }).thenApply(result -> null);
    }

    @Override
    public CompletableFuture<Void> linkSocialProvider(UserCommand.LinkSocialProviderCommand command) {
        return commands.send(command);
    }

}
