package com.votaseguro.voterregistry.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ResidenceTest {

    @Test
    void summaryFollowsTheEcuadorianAddressFormat() {
        assertThat(new Residence("170150", "Av. 10 de Agosto", "Colon", "N24-15", null).summary())
                .isEqualTo("Av. 10 de Agosto N24-15 y Colon");
        assertThat(new Residence("170150", "Av. America", null, null, "Edificio azul").summary())
                .isEqualTo("Av. America");
        assertThat(Residence.EMPTY.summary()).isNull();
    }
}
