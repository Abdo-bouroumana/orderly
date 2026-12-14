package net.bouroumana.ordermanagement.auth;

import net.bouroumana.ordermanagement.user.Role;

public record AuthenticatedUser(Long id, Role role) {

}
