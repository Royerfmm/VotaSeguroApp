package com.votaseguro.voterregistry.application.port.in;

import com.votaseguro.voterregistry.domain.model.ContactInfo;
import com.votaseguro.voterregistry.domain.model.Voter;

/**
 * Operations a voter performs on their own record. The voter is identified by the national id
 * carried in the access token.
 */
public interface ManageOwnProfileUseCase {

    Voter getOwnProfile(String nationalId);

    Voter updateOwnContact(String nationalId, ContactInfo contact, String transactionId);
}
