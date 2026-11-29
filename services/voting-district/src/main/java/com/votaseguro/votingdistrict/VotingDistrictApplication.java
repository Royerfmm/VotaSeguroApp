package com.votaseguro.votingdistrict;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class VotingDistrictApplication {

    public static void main(String[] args) {
        SpringApplication.run(VotingDistrictApplication.class, args);
    }
}
