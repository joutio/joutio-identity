package com.joutio.identity.infrastructure.config;

import com.joutio.identity.application.service.LoginCodeSettings;
import com.joutio.identity.infrastructure.properties.AppProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Les réglages des codes de connexion, depuis {@code app.auth}. */
@Configuration
public class LoginCodeConfiguration {

    @Bean
    LoginCodeSettings loginCodeSettings(AppProperties properties) {
        AppProperties.Auth auth = properties.auth();
        return new LoginCodeSettings(auth.devFixedCode(), auth.loadTest().emailDomain(), auth.loadTest().code());
    }
}
