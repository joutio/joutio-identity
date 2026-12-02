package com.joutio.identity.infrastructure.config;

import com.joutio.identity.domain.model.AccountPolicy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import java.time.Instant;

/** Règles du compte en vigueur ({@code joutio.account.*}) : date de naissance exigée, version des CGU. */
@Configuration(proxyBeanMethods = false)
public class AccountPolicyConfiguration {

    @Bean
    AccountPolicy accountPolicy(@Value("${joutio.account.birth-date-required-since:}") String birthDateRequiredSince,
                                @Value("${joutio.account.terms-version:}") String termsVersion) {
        return new AccountPolicy(
                StringUtils.hasText(birthDateRequiredSince) ? Instant.parse(birthDateRequiredSince) : null,
                StringUtils.hasText(termsVersion) ? termsVersion : null);
    }
}
