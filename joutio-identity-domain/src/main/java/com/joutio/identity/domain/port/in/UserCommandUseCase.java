package com.joutio.identity.domain.port.in;

import com.joutio.identity.domain.command.UserCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Commandes du compte envoyées par l'authentification et le seed. */
@PrimaryPort
public interface UserCommandUseCase {

    /** Réserve l'email puis inscrit le compte ; {@code UserAlreadyExistsProblem} si l'email est déjà pris. */
    CompletableFuture<Void> register(UserCommand.RegisterUserCommand command);

    CompletableFuture<Void> linkSocialProvider(UserCommand.LinkSocialProviderCommand command);
}
