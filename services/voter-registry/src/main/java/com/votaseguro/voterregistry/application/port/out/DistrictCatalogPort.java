package com.votaseguro.voterregistry.application.port.out;

/**
 * Codes of the voting district catalogs (INEC parishes and UCE faculties).
 */
public interface DistrictCatalogPort {

    boolean parishExists(String parishCode);

    boolean facultyExists(String facultyCode);
}
