package com.votaseguro.auth.adapter.in.web.dto;

import com.votaseguro.auth.domain.model.Role;
import jakarta.validation.constraints.NotEmpty;
import java.util.Set;

public record ChangeRolesRequest(@NotEmpty Set<Role> roles) {
}
