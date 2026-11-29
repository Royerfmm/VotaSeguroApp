package com.votaseguro.voterregistry;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class VoterRegistryApplication {

    public static void main(String[] args) {
        SpringApplication.run(VoterRegistryApplication.class, args);
    }
}
