package com.votaseguro.auth.config;

import com.votaseguro.auth.application.port.in.AdministerAccountsUseCase;
import com.votaseguro.auth.application.port.in.ChangePasswordUseCase;
import com.votaseguro.auth.application.port.in.LoginUseCase;
import com.votaseguro.auth.application.port.in.ManageSessionUseCase;
import com.votaseguro.auth.application.port.out.AccountEventPublisherPort;
import com.votaseguro.auth.application.port.out.AuthenticationProviderPort;
import com.votaseguro.auth.application.port.out.PasswordGeneratorPort;
import com.votaseguro.auth.application.port.out.PasswordHasherPort;
import com.votaseguro.auth.application.port.out.SessionRepositoryPort;
import com.votaseguro.auth.application.port.out.TokenIssuerPort;
import com.votaseguro.auth.application.port.out.TransactionLogPort;
import com.votaseguro.auth.application.port.out.UserAccountRepositoryPort;
import com.votaseguro.auth.application.service.AccountAdministrationService;
import com.votaseguro.auth.application.service.ChangePasswordService;
import com.votaseguro.auth.application.service.LoginService;
import com.votaseguro.auth.application.service.SessionPolicy;
import com.votaseguro.auth.application.service.SessionService;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the framework-free application services to their adapters.
 */
@Configuration
public class UseCaseConfig {

    @Bean
    SessionPolicy sessionPolicy(SessionProperties properties) {
        return new SessionPolicy(properties.idleTimeout());
    }

    @Bean
    LoginUseCase loginUseCase(AuthenticationProviderPort authenticationProvider, SessionRepositoryPort sessions,
                              TokenIssuerPort tokenIssuer, TransactionLogPort transactionLog,
                              SessionPolicy sessionPolicy, Clock clock) {
        return new LoginService(authenticationProvider, sessions, tokenIssuer, transactionLog, sessionPolicy, clock);
    }

    @Bean
    ManageSessionUseCase manageSessionUseCase(SessionRepositoryPort sessions, UserAccountRepositoryPort accounts,
                                              TokenIssuerPort tokenIssuer, TransactionLogPort transactionLog,
                                              SessionPolicy sessionPolicy, Clock clock) {
        return new SessionService(sessions, accounts, tokenIssuer, transactionLog, sessionPolicy, clock);
    }

    @Bean
    AdministerAccountsUseCase administerAccountsUseCase(UserAccountRepositoryPort accounts,
                                                        SessionRepositoryPort sessions,
                                                        PasswordHasherPort passwordHasher,
                                                        PasswordGeneratorPort passwordGenerator,
                                                        AccountEventPublisherPort eventPublisher,
                                                        TransactionLogPort transactionLog, Clock clock) {
        return new AccountAdministrationService(accounts, sessions, passwordHasher, passwordGenerator, eventPublisher,
                transactionLog, clock);
    }

    @Bean
    ChangePasswordUseCase changePasswordUseCase(UserAccountRepositoryPort accounts, PasswordHasherPort passwordHasher,
                                                TokenIssuerPort tokenIssuer, TransactionLogPort transactionLog) {
        return new ChangePasswordService(accounts, passwordHasher, tokenIssuer, transactionLog);
    }
}
