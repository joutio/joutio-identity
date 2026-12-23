package com.joutio.identity.application.config;

import com.joutio.identity.domain.model.EmailAddress;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Les adresses qui amorcent le rôle d'administrateur ({@code JOUTIO_ADMIN_EMAILS}) : un compte qui s'inscrit avec l'une
 * d'elles est nommé par le compte système ; ensuite, seule la console nomme et retire.
 */
public record StaffBootstrapSettings(Set<String> emails) {

    public StaffBootstrapSettings {
        emails = emails.stream()
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(value -> value.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    public boolean listed(EmailAddress email) {
        return emails.contains(email.value().trim().toLowerCase(Locale.ROOT));
    }
}
