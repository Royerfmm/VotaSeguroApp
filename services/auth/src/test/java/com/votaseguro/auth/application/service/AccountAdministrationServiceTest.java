package com.votaseguro.auth.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.votaseguro.auth.application.port.in.AdministerAccountsUseCase.CreateVoterAccountCommand;
import com.votaseguro.auth.application.port.out.AccountEventPublisherPort;
import com.votaseguro.auth.application.port.out.AccountEventPublisherPort.EventPublicationException;
import com.votaseguro.auth.application.port.out.AccountEventPublisherPort.VoterAccountCreated;
import com.votaseguro.auth.application.port.out.PasswordHasherPort;
import com.votaseguro.auth.application.port.out.TransactionLogPort;
import com.votaseguro.auth.application.port.out.UserAccountRepositoryPort;
import com.votaseguro.auth.domain.exception.DuplicateAccountException;
import com.votaseguro.auth.domain.exception.InvalidRoleAssignmentException;
import com.votaseguro.auth.domain.model.ClientType;
import com.votaseguro.auth.domain.model.Role;
import com.votaseguro.auth.domain.model.SessionEndReason;
import com.votaseguro.auth.domain.model.UserAccount;
import com.votaseguro.auth.domain.model.UserSession;
import com.votaseguro.auth.domain.model.WelcomeStatus;
import com.votaseguro.auth.support.InMemorySessionRepository;
import com.votaseguro.auth.support.MutableClock;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AccountAdministrationServiceTest {

    private static final String TXN = "txn-12345678";

    private final Map<String, UserAccount> store = new HashMap<>();
    private final UserAccountRepositoryPort accounts = new UserAccountRepositoryPort() {
        @Override
        public Optional<UserAccount> findByUsername(String username) {
            return Optional.ofNullable(store.get(username));
        }

        @Override
        public Optional<UserAccount> findById(UUID id) {
            return store.values().stream().filter(a -> a.id().equals(id)).findFirst();
        }

        @Override
        public boolean existsByUsername(String username) {
            return store.containsKey(username);
        }

        @Override
        public UserAccount save(UserAccount account) {
            store.put(account.username(), account);
            return account;
        }
    };
    private final PasswordHasherPort hasher = new PasswordHasherPort() {
        @Override
        public String hash(String rawPassword) {
            return "hashed:" + rawPassword;
        }

        @Override
        public boolean matches(String rawPassword, String hash) {
            return hash.equals("hashed:" + rawPassword);
        }
    };
    private final InMemorySessionRepository sessions = new InMemorySessionRepository();
    private final AccountEventPublisherPort publisher = mock(AccountEventPublisherPort.class);
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-01T13:00:00Z"));
    private final AccountAdministrationService service = new AccountAdministrationService(accounts, sessions, hasher,
            () -> "Temp4Password", publisher, mock(TransactionLogPort.class), clock);

    private UserAccount createVoter() {
        return service.createVoterAccount(
                new CreateVoterAccountCommand("1712345675", "Ana Torres", "ana@uce.edu.ec"), TXN, "admin");
    }

    @Test
    void createsVoterWithTemporaryPasswordAndPublishesWelcome() {
        UserAccount created = createVoter();

        assertThat(created.roles()).containsExactly(Role.VOTER);
        assertThat(created.mustChangePassword()).isTrue();
        assertThat(created.passwordHash()).isEqualTo("hashed:Temp4Password");
        assertThat(created.welcomeStatus()).isEqualTo(WelcomeStatus.QUEUED);
        ArgumentCaptor<VoterAccountCreated> event = ArgumentCaptor.forClass(VoterAccountCreated.class);
        verify(publisher).publish(event.capture());
        assertThat(event.getValue().temporaryPassword()).isEqualTo("Temp4Password");
        assertThat(event.getValue().email()).isEqualTo("ana@uce.edu.ec");
        assertThat(event.getValue().transactionId()).isEqualTo(TXN);
    }

    @Test
    void updatesNameAndEmailUsedByTheWelcomeEmail() {
        createVoter();

        UserAccount updated = service.updateProfile("1712345675", "Ana Maria Torres", "ana.torres@uce.edu.ec", TXN,
                "admin");

        assertThat(updated.fullName()).isEqualTo("Ana Maria Torres");
        assertThat(updated.email()).isEqualTo("ana.torres@uce.edu.ec");
        assertThat(updated.roles()).containsExactly(Role.VOTER);
    }

    @Test
    void keepsTheAccountAndMarksWelcomeFailedWhenTheBrokerIsDown() {
        doThrow(new EventPublicationException("down", null)).when(publisher).publish(any());

        UserAccount created = createVoter();

        assertThat(store).containsKey("1712345675");
        assertThat(created.welcomeStatus()).isEqualTo(WelcomeStatus.FAILED);
    }

    @Test
    void rejectsDuplicateUsername() {
        createVoter();

        assertThatThrownBy(this::createVoter).isInstanceOf(DuplicateAccountException.class);
    }

    @Test
    void promotesVoterToPollingOfficerAndEndsOpenSessions() {
        UserAccount voter = createVoter();
        sessions.insert(UserSession.open(voter.id(), ClientType.MOBILE, null, clock.instant()));

        UserAccount updated = service.changeRoles("1712345675", Set.of(Role.VOTER, Role.POLLING_OFFICER), TXN,
                "admin");

        assertThat(updated.roles()).containsExactlyInAnyOrder(Role.VOTER, Role.POLLING_OFFICER);
        assertThat(sessions.all()).allSatisfy(s -> assertThat(s.endReason())
                .isEqualTo(SessionEndReason.ACCOUNT_CHANGED));
    }

    @Test
    void refusesToRemoveVoterOrToAssignStaffRoles() {
        createVoter();

        assertThatThrownBy(() -> service.changeRoles("1712345675", Set.of(Role.POLLING_OFFICER), TXN, "admin"))
                .isInstanceOf(InvalidRoleAssignmentException.class);
        assertThatThrownBy(() -> service.changeRoles("1712345675", Set.of(Role.VOTER, Role.ADMINISTRATOR), TXN,
                "admin")).isInstanceOf(InvalidRoleAssignmentException.class);
    }

    @Test
    void refusesToChangeRolesOfStaffAccounts() {
        accounts.save(UserAccount.of(UUID.randomUUID(), "admin", "h", Role.ADMINISTRATOR, true));

        assertThatThrownBy(() -> service.changeRoles("admin", Set.of(Role.VOTER), TXN, "admin"))
                .isInstanceOf(InvalidRoleAssignmentException.class);
    }

    @Test
    void deactivationEndsSessions() {
        UserAccount voter = createVoter();
        sessions.insert(UserSession.open(voter.id(), ClientType.MOBILE, null, clock.instant()));

        assertThat(service.changeStatus("1712345675", false, TXN, "admin").active()).isFalse();
        assertThat(sessions.findOpenByAccount(voter.id())).isEmpty();
    }

    @Test
    void administratorEndsSessionsOfAnOfficer() {
        UserAccount voter = createVoter();
        sessions.insert(UserSession.open(voter.id(), ClientType.DESKTOP, "PC 1", clock.instant()));

        assertThat(service.endSessions("1712345675", TXN, "admin")).isEqualTo(1);
        assertThat(sessions.all().getFirst().endReason()).isEqualTo(SessionEndReason.ADMIN);
    }
}
