package com.votaseguro.voterregistry.application.service;

import com.votaseguro.voterregistry.application.port.in.FindVoterUseCase;
import com.votaseguro.voterregistry.application.port.in.ListPollingPlacesUseCase;
import com.votaseguro.voterregistry.application.port.in.ManageOwnProfileUseCase;
import com.votaseguro.voterregistry.application.port.in.PageResult;
import com.votaseguro.voterregistry.application.port.in.RegisterVoterUseCase;
import com.votaseguro.voterregistry.application.port.in.SearchVotersUseCase;
import com.votaseguro.voterregistry.application.port.in.UpdateVoterUseCase;
import com.votaseguro.voterregistry.application.port.in.VoterFields;
import com.votaseguro.voterregistry.application.port.out.AccountServicePort;
import com.votaseguro.voterregistry.application.port.out.DistrictCatalogPort;
import com.votaseguro.voterregistry.application.port.out.PollingPlaceRepositoryPort;
import com.votaseguro.voterregistry.application.port.out.TransactionLogPort;
import com.votaseguro.voterregistry.application.port.out.VoterRepositoryPort;
import com.votaseguro.voterregistry.domain.exception.DuplicateVoterException;
import com.votaseguro.voterregistry.domain.exception.PollingPlaceNotFoundException;
import com.votaseguro.voterregistry.domain.exception.VoterNotFoundException;
import com.votaseguro.voterregistry.domain.exception.VoterValidationException;
import com.votaseguro.voterregistry.domain.model.AccountStatus;
import com.votaseguro.voterregistry.domain.model.ContactInfo;
import com.votaseguro.voterregistry.domain.model.FieldIssue;
import com.votaseguro.voterregistry.domain.model.NationalId;
import com.votaseguro.voterregistry.domain.model.PollingPlace;
import com.votaseguro.voterregistry.domain.model.Voter;
import com.votaseguro.voterregistry.domain.model.VoterDetails;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Voter registration, editing, search and the voter's own profile.
 */
public class VoterService implements RegisterVoterUseCase, UpdateVoterUseCase, SearchVotersUseCase,
        FindVoterUseCase, ManageOwnProfileUseCase, ListPollingPlacesUseCase {

    static final int MAX_PAGE_SIZE = 100;

    private final VoterRepositoryPort voters;
    private final PollingPlaceRepositoryPort pollingPlaces;
    private final TransactionLogPort transactionLog;
    private final DistrictCatalogPort catalog;
    private final AccountServicePort accountService;
    private final AccountProvisioner provisioner;
    private final Clock clock;

    public VoterService(VoterRepositoryPort voters, PollingPlaceRepositoryPort pollingPlaces,
                        TransactionLogPort transactionLog, DistrictCatalogPort catalog,
                        AccountServicePort accountService, AccountProvisioner provisioner, Clock clock) {
        this.voters = voters;
        this.pollingPlaces = pollingPlaces;
        this.transactionLog = transactionLog;
        this.catalog = catalog;
        this.accountService = accountService;
        this.provisioner = provisioner;
        this.clock = clock;
    }

    @Override
    public Voter register(RegisterVoterCommand command, String transactionId, String requestedBy) {
        VoterDetails details = validate(command.voter());
        if (voters.existsByNationalId(details.nationalId())) {
            transactionLog.record(transactionId, "VOTER_REGISTER", "REJECTED", details.nationalId().value(),
                    requestedBy);
            throw new DuplicateVoterException(details.nationalId().value());
        }
        PollingPlace place = pollingPlace(command.pollingPlaceCode(), command.tableNumber());
        Instant now = clock.instant();
        Voter voter = new Voter(UUID.randomUUID(), details.nationalId(), details.firstName(), details.lastName(),
                details.birthDate(), details.contact(), details.residence(), details.facultyCode(), place,
                place == null ? null : command.tableNumber(), true, AccountStatus.PENDING, null, now, now);
        Voter saved = voters.save(voter);
        transactionLog.record(transactionId, "VOTER_REGISTER", "SUCCESS", saved.nationalId().value(), requestedBy);
        return provisioner.provision(saved, transactionId);
    }

    @Override
    public Voter update(String nationalId, UpdateVoterCommand command, String transactionId, String requestedBy) {
        Voter current = require(nationalId);
        VoterFields fields = command.voter();
        VoterDetails details = validate(new VoterFields(current.nationalId().value(), fields.firstName(),
                fields.lastName(), fields.birthDate(), fields.email(), fields.phone(), fields.parishCode(),
                fields.mainStreet(), fields.secondaryStreet(), fields.houseNumber(), fields.addressReference(),
                fields.facultyCode()));
        PollingPlace place = pollingPlace(command.pollingPlaceCode(), command.tableNumber());
        Voter updated = current.withDetails(details, place, place == null ? null : command.tableNumber(),
                clock.instant());
        boolean profileChanged = !Objects.equals(current.fullName(), updated.fullName())
                || !Objects.equals(current.contact().email(), updated.contact().email());
        if (profileChanged && current.accountStatus() == AccountStatus.CREATED) {
            // Auth first: if it is down nothing changes, so both services keep the same name and e-mail.
            accountService.updateProfile(nationalId, updated.fullName(), updated.contact().email(), transactionId);
        }
        Voter saved = voters.save(updated);
        transactionLog.record(transactionId, "VOTER_UPDATE", "SUCCESS", nationalId, requestedBy);
        return saved;
    }

    @Override
    public Voter changeStatus(String nationalId, boolean active, String transactionId, String requestedBy) {
        Voter current = require(nationalId);
        if (current.accountStatus() == AccountStatus.CREATED) {
            accountService.changeStatus(nationalId, active, transactionId);
        }
        Voter saved = voters.save(current.withActive(active, clock.instant()));
        transactionLog.record(transactionId, active ? "VOTER_ACTIVATE" : "VOTER_DEACTIVATE", "SUCCESS", nationalId,
                requestedBy);
        return saved;
    }

    @Override
    public PageResult<Voter> search(VoterSearchCriteria criteria, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        VoterSearchCriteria safe = criteria == null ? VoterSearchCriteria.ALL : new VoterSearchCriteria(
                blankToNull(criteria.text()), blankToNull(criteria.facultyCode()), criteria.accountStatus());
        return voters.search(safe, safePage, safeSize);
    }

    @Override
    public Voter findByNationalId(String nationalId, String transactionId, String requestedBy) {
        NationalId id = new NationalId(nationalId);
        Voter voter = voters.findByNationalId(id).orElse(null);
        transactionLog.record(transactionId, "VOTER_LOOKUP", voter == null ? "NOT_FOUND" : "SUCCESS",
                id.value(), requestedBy);
        if (voter == null) {
            throw new VoterNotFoundException();
        }
        return voter;
    }

    @Override
    public Voter getOwnProfile(String nationalId) {
        return require(nationalId);
    }

    @Override
    public Voter updateOwnContact(String nationalId, ContactInfo contact, String transactionId) {
        Voter current = require(nationalId);
        String email = contact.email() == null ? current.contact().email() : contact.email().strip().toLowerCase();
        Voter updated = voters.save(current.withContact(new ContactInfo(email, contact.phone()), clock.instant()));
        transactionLog.record(transactionId, "VOTER_CONTACT_UPDATE", "SUCCESS", nationalId, nationalId);
        return updated;
    }

    @Override
    public List<PollingPlace> listAll() {
        return pollingPlaces.findAll();
    }

    private VoterDetails validate(VoterFields fields) {
        VoterValidator.Outcome outcome = new VoterValidator(catalog, clock).validate(fields);
        if (!outcome.valid()) {
            throw new VoterValidationException(outcome.issues());
        }
        return outcome.details();
    }

    private PollingPlace pollingPlace(String code, Integer tableNumber) {
        String clean = blankToNull(code);
        if (clean == null && tableNumber == null) {
            return null;
        }
        if (clean == null || tableNumber == null || tableNumber < 1) {
            throw new VoterValidationException(List.of(new FieldIssue(clean == null ? "pollingPlaceCode"
                    : "tableNumber", "REQUIRED", "Polling place and table number are assigned together")));
        }
        return pollingPlaces.findByCode(clean).orElseThrow(() -> new PollingPlaceNotFoundException(clean));
    }

    private Voter require(String nationalId) {
        return voters.findByNationalId(new NationalId(nationalId)).orElseThrow(VoterNotFoundException::new);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
