package com.joutio.identity.infrastructure.config;

import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.identity.domain.query.AccountPolicy;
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
        Instant birthDateRequiredFrom = null;
        if (StringUtils.hasText(birthDateRequiredSince)) {
            birthDateRequiredFrom = Instant.parse(birthDateRequiredSince);
        }
        TermsVersion currentTermsVersion = null;
        if (StringUtils.hasText(termsVersion)) {
            currentTermsVersion = new TermsVersion(termsVersion);
        }
        return new AccountPolicy(birthDateRequiredFrom, currentTermsVersion);
    }
}
