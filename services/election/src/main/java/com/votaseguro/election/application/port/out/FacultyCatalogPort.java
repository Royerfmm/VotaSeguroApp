package com.votaseguro.election.application.port.out;

/**
 * UCE faculty codes, owned by the voting district service.
 */
public interface FacultyCatalogPort {

    boolean facultyExists(String facultyCode);
}
