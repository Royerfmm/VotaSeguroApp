package com.votaseguro.voterregistry.config;

import com.votaseguro.voterregistry.application.port.out.PollingPlaceRepositoryPort;
import com.votaseguro.voterregistry.application.port.out.VoterRepositoryPort;
import com.votaseguro.voterregistry.domain.model.AccountStatus;
import com.votaseguro.voterregistry.domain.model.ContactInfo;
import com.votaseguro.voterregistry.domain.model.NationalId;
import com.votaseguro.voterregistry.domain.model.PollingPlace;
import com.votaseguro.voterregistry.domain.model.Residence;
import com.votaseguro.voterregistry.domain.model.Voter;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Loads sample polling places and voters for local development. Active only in the "dev" profile.
 * Voter 1712345675 matches the "voter" test account seeded by the auth service, so its account is CREATED;
 * the other two start PENDING to try the "create account" action of the web console.
 */
@Component
@Profile("dev")
public class DevDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final PollingPlaceRepositoryPort pollingPlaces;
    private final VoterRepositoryPort voters;
    private final Clock clock;

    public DevDataSeeder(PollingPlaceRepositoryPort pollingPlaces, VoterRepositoryPort voters, Clock clock) {
        this.pollingPlaces = pollingPlaces;
        this.voters = voters;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<PollingPlace> places = List.of(
                new PollingPlace(UUID.randomUUID(), "PP-UIO-001", "Unidad Educativa Central",
                        "Av. 10 de Agosto N24-15", "Quito", "Pichincha"),
                new PollingPlace(UUID.randomUUID(), "PP-UIO-002", "Colegio Nacional Mejia",
                        "Calle Ante y Venezuela", "Quito", "Pichincha"),
                new PollingPlace(UUID.randomUUID(), "PP-GYE-001", "Unidad Educativa Vicente Rocafuerte",
                        "Av. Vicente Rocafuerte 1001", "Guayaquil", "Guayas"));
        for (PollingPlace place : places) {
            if (!pollingPlaces.existsByCode(place.code())) {
                pollingPlaces.save(place);
                log.info("Seeded development polling place {}", place.code());
            }
        }
        seedVoter("1712345675", "Maria", "Andrade", LocalDate.of(1995, 3, 14), "votante.prueba@uce.edu.ec",
                new Residence("170150", "Av. America", "Av. Universitaria", "N24-15", "Junto a la UCE"), "FICA",
                "PP-UIO-001", 12, AccountStatus.CREATED);
        seedVoter("0912345675", "Carlos", "Benitez", LocalDate.of(1988, 7, 2), "carlos.benitez@example.com",
                new Residence("090150", "Av. 9 de Octubre", "Boyaca", "1001", null), "FCA", null, null,
                AccountStatus.PENDING);
        seedVoter("0102030400", "Lucia", "Cordero", LocalDate.of(2001, 11, 23), "lucia.cordero@example.com",
                new Residence("170157", "Av. Pampite", "Calle Chimborazo", "S2-40", "Casa blanca"), "FCM",
                "PP-UIO-002", 7, AccountStatus.PENDING);
    }

    private void seedVoter(String nationalId, String firstName, String lastName, LocalDate birthDate, String email,
                           Residence residence, String facultyCode, String pollingPlaceCode, Integer tableNumber,
                           AccountStatus accountStatus) {
        NationalId id = new NationalId(nationalId);
        if (voters.existsByNationalId(id)) {
            return;
        }
        PollingPlace place = pollingPlaceCode == null ? null : pollingPlaces.findByCode(pollingPlaceCode).orElseThrow();
        Instant now = clock.instant();
        voters.save(new Voter(UUID.randomUUID(), id, firstName, lastName, birthDate,
                new ContactInfo(email, "0991234567"), residence, facultyCode, place, tableNumber, true, accountStatus,
                null, now, now));
        log.info("Seeded development voter {}", nationalId);
    }
}
