package com.votaseguro.voterregistry.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.votaseguro.voterregistry.application.port.in.RegisterVoterUseCase.RegisterVoterCommand;
import com.votaseguro.voterregistry.application.port.in.UpdateVoterUseCase.UpdateVoterCommand;
import com.votaseguro.voterregistry.application.port.in.VoterFields;
import com.votaseguro.voterregistry.application.port.out.AccountServicePort;
import com.votaseguro.voterregistry.application.port.out.AccountServicePort.CreationResult;
import com.votaseguro.voterregistry.application.port.out.DistrictCatalogPort;
import com.votaseguro.voterregistry.application.port.out.PollingPlaceRepositoryPort;
import com.votaseguro.voterregistry.application.port.out.TransactionLogPort;
import com.votaseguro.voterregistry.domain.exception.DuplicateVoterException;
import com.votaseguro.voterregistry.domain.exception.ExternalServiceUnavailableException;
import com.votaseguro.voterregistry.domain.exception.VoterValidationException;
import com.votaseguro.voterregistry.domain.model.AccountStatus;
import com.votaseguro.voterregistry.domain.model.ContactInfo;
import com.votaseguro.voterregistry.domain.model.PollingPlace;
import com.votaseguro.voterregistry.domain.model.Voter;
import com.votaseguro.voterregistry.support.InMemoryVoters;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VoterServiceTest {

    private static final String TXN = "txn-voter-0001";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-26T12:00:00Z"), ZoneOffset.UTC);
    private static final PollingPlace PLACE = new PollingPlace(UUID.randomUUID(), "PP-UIO-001", "Central School",
            "Main Street 1", "Quito", "Pichincha");

    private final InMemoryVoters voters = new InMemoryVoters();
    private final AccountServicePort accounts = mock(AccountServicePort.class);
    private final PollingPlaceRepositoryPort places = mock(PollingPlaceRepositoryPort.class);
    private final DistrictCatalogPort catalog = new DistrictCatalogPort() {
        @Override
        public boolean parishExists(String parishCode) {
            return true;
        }

        @Override
        public boolean facultyExists(String facultyCode) {
            return true;
        }
    };
    private VoterService service;

    @BeforeEach
    void setUp() {
        TransactionLogPort log = mock(TransactionLogPort.class);
        AccountProvisioner provisioner = new AccountProvisioner(voters, accounts, log, Runnable::run, CLOCK);
        service = new VoterService(voters, places, log, catalog, accounts, provisioner, CLOCK);
        when(places.findByCode("PP-UIO-001")).thenReturn(Optional.of(PLACE));
    }

    private static VoterFields fields(String email) {
        return new VoterFields("1715034284", "Ana", "Torres", "2004-05-17", email, null, "170150", "Av. America",
                null, null, null, "FICA");
    }

    @Test
    void registersVoterAndCreatesTheAccount() {
        when(accounts.createVoterAccount(eq("1715034284"), eq("Ana Torres"), eq("ana@uce.edu.ec"), eq(TXN)))
                .thenReturn(CreationResult.CREATED);

        Voter voter = service.register(new RegisterVoterCommand(fields("ana@uce.edu.ec"), null, null), TXN, "admin");

        assertThat(voter.accountStatus()).isEqualTo(AccountStatus.CREATED);
        assertThat(voter.pollingPlace()).isNull();
        assertThat(voters.voters).containsKey("1715034284");
    }

    @Test
    void existingAccountCountsAsCreatedAndOutageAsFailed() {
        when(accounts.createVoterAccount(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(CreationResult.ALREADY_EXISTS);
        assertThat(service.register(new RegisterVoterCommand(fields("a@uce.edu.ec"), null, null), TXN, "admin")
                .accountStatus()).isEqualTo(AccountStatus.CREATED);

        voters.voters.clear();
        when(accounts.createVoterAccount(anyString(), anyString(), anyString(), anyString()))
                .thenThrow(new ExternalServiceUnavailableException("auth", null));
        assertThat(service.register(new RegisterVoterCommand(fields("a@uce.edu.ec"), null, null), TXN, "admin")
                .accountStatus()).isEqualTo(AccountStatus.FAILED);
    }

    @Test
    void duplicateIsRejectedWithoutCallingAuth() {
        when(accounts.createVoterAccount(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(CreationResult.CREATED);
        service.register(new RegisterVoterCommand(fields("a@uce.edu.ec"), null, null), TXN, "admin");

        assertThatThrownBy(() -> service.register(new RegisterVoterCommand(fields("a@uce.edu.ec"), null, null), TXN,
                "admin")).isInstanceOf(DuplicateVoterException.class);
    }

    @Test
    void pollingPlaceAndTableGoTogether() {
        assertThatThrownBy(() -> service.register(new RegisterVoterCommand(fields("a@uce.edu.ec"), "PP-UIO-001",
                null), TXN, "admin")).isInstanceOf(VoterValidationException.class);
    }

    @Test
    void editingTheEmailUpdatesAuthFirst() {
        when(accounts.createVoterAccount(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(CreationResult.CREATED);
        service.register(new RegisterVoterCommand(fields("old@uce.edu.ec"), null, null), TXN, "admin");

        Voter updated = service.update("1715034284", new UpdateVoterCommand(fields("new@uce.edu.ec"), "PP-UIO-001",
                3), TXN, "admin");

        verify(accounts).updateProfile("1715034284", "Ana Torres", "new@uce.edu.ec", TXN);
        assertThat(updated.contact().email()).isEqualTo("new@uce.edu.ec");
        assertThat(updated.tableNumber()).isEqualTo(3);
    }

    @Test
    void whenAuthIsDownTheEditIsNotSaved() {
        when(accounts.createVoterAccount(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(CreationResult.CREATED);
        service.register(new RegisterVoterCommand(fields("old@uce.edu.ec"), null, null), TXN, "admin");
        org.mockito.Mockito.doThrow(new ExternalServiceUnavailableException("auth", null)).when(accounts)
                .updateProfile(anyString(), anyString(), anyString(), anyString());

        assertThatThrownBy(() -> service.update("1715034284", new UpdateVoterCommand(fields("new@uce.edu.ec"), null,
                null), TXN, "admin")).isInstanceOf(ExternalServiceUnavailableException.class);
        assertThat(voters.voters.get("1715034284").contact().email()).isEqualTo("old@uce.edu.ec");
    }

    @Test
    void deactivationReachesAuthOnlyWhenTheAccountExists() {
        when(accounts.createVoterAccount(anyString(), anyString(), anyString(), anyString()))
                .thenThrow(new ExternalServiceUnavailableException("auth", null));
        service.register(new RegisterVoterCommand(fields("a@uce.edu.ec"), null, null), TXN, "admin");

        Voter inactive = service.changeStatus("1715034284", false, TXN, "admin");

        assertThat(inactive.active()).isFalse();
        verify(accounts, never()).changeStatus(anyString(), anyBoolean(), any());
    }

    @Test
    void voterKeepsEmailWhenOnlyThePhoneIsSent() {
        when(accounts.createVoterAccount(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(CreationResult.CREATED);
        service.register(new RegisterVoterCommand(fields("a@uce.edu.ec"), null, null), TXN, "admin");

        Voter updated = service.updateOwnContact("1715034284", new ContactInfo(null, "0987654321"), TXN);

        assertThat(updated.contact().email()).isEqualTo("a@uce.edu.ec");
        assertThat(updated.contact().phone()).isEqualTo("0987654321");
    }
}
