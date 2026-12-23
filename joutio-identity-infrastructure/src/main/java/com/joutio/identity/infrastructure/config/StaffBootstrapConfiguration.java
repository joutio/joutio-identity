package com.joutio.identity.infrastructure.config;

import com.joutio.identity.application.config.StaffBootstrapSettings;
import com.joutio.identity.infrastructure.properties.AppProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Set;

/** Les adresses qui amorcent le rôle d'administrateur, depuis {@code app.authorization-server.admin-emails}. */
@Configuration
public class StaffBootstrapConfiguration {

    @Bean
    StaffBootstrapSettings staffBootstrapSettings(AppProperties properties) {
        return new StaffBootstrapSettings(Set.of(properties.authorizationServer().adminEmails().split(",")));
    }
}
