package com.votaseguro.voterregistry.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.votaseguro.voterregistry.application.port.in.ImportVotersUseCase.ImportCommand;
import com.votaseguro.voterregistry.application.port.in.ImportVotersUseCase.ImportRow;
import com.votaseguro.voterregistry.application.port.in.VoterFields;
import com.votaseguro.voterregistry.application.port.out.AccountServicePort;
import com.votaseguro.voterregistry.application.port.out.AccountServicePort.CreationResult;
import com.votaseguro.voterregistry.application.port.out.DistrictCatalogPort;
import com.votaseguro.voterregistry.application.port.out.TransactionLogPort;
import com.votaseguro.voterregistry.domain.exception.InvalidImportFileException;
import com.votaseguro.voterregistry.domain.model.AccountStatus;
import com.votaseguro.voterregistry.domain.model.VoterImport;
import com.votaseguro.voterregistry.support.InMemoryVoters;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class VoterImportServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-26T12:00:00Z"), ZoneOffset.UTC);

    private final InMemoryVoters store = new InMemoryVoters();
    private final AccountServicePort accounts = mock(AccountServicePort.class);
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final DistrictCatalogPort catalog = new DistrictCatalogPort() {
        @Override
        public boolean parishExists(String parishCode) {
            return "170150".equals(parishCode);
        }

        @Override
        public boolean facultyExists(String facultyCode) {
            return true;
        }
    };
    private final TransactionLogPort log = mock(TransactionLogPort.class);
    private final VoterImportService service = new VoterImportService(store, store, catalog,
            new AccountProvisioner(store, accounts, log, executor, CLOCK), log, CLOCK, 3);

    private static ImportRow row(int line, String nationalId, String parish) {
        return new ImportRow(line, new VoterFields(nationalId, "Ana", "Torres", "2004-05-17", "a@uce.edu.ec", null,
                parish, "Av. America", null, null, null, null));
    }

    @Test
    void importsValidRowsAndCreatesAccountsInTheBackground() throws Exception {
        when(accounts.createVoterAccount(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(CreationResult.CREATED);

        VoterImport result = service.importVoters(new ImportCommand("v.csv", List.of(row(2, "1715034284", "170150"),
                row(3, "1722334453", "000000")), false), "txn-1", "admin");
        executor.shutdown();
        executor.awaitTermination(5, TimeUnit.SECONDS);

        assertThat(result.importedRows()).isEqualTo(1);
        assertThat(result.errors()).singleElement().satisfies(error -> {
            assertThat(error.line()).isEqualTo(3);
            assertThat(error.code()).isEqualTo("UNKNOWN_PARISH");
        });
        assertThat(store.voters.get("1715034284").accountStatus()).isEqualTo(AccountStatus.CREATED);
        assertThat(service.getImport(result.id()).accounts().created()).isEqualTo(1);
    }

    @Test
    void dryRunSavesNothing() {
        VoterImport result = service.importVoters(new ImportCommand("v.csv", List.of(row(2, "1715034284", "170150")),
                true), "txn-1", "admin");

        assertThat(result.id()).isNull();
        assertThat(result.importedRows()).isEqualTo(1);
        assertThat(store.voters).isEmpty();
    }

    @Test
    void filesOverTheLimitAreRefused() {
        List<ImportRow> rows = List.of(row(2, "1715034284", "170150"), row(3, "1715034284", "170150"),
                row(4, "1715034284", "170150"), row(5, "1715034284", "170150"));

        assertThatThrownBy(() -> service.importVoters(new ImportCommand("v.csv", rows, false), "txn", "admin"))
                .isInstanceOfSatisfying(InvalidImportFileException.class,
                        ex -> assertThat(ex.code()).isEqualTo("IMPORT_TOO_LARGE"));
    }
}
