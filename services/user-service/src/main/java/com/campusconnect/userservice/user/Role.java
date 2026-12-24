package com.campusconnect.userservice.user;

/**
 * The one global role of a user (F01 decision D2).
 *
 * <p>STUDENT and FACULTY are derived from the university email address, never chosen by the client.
 * ADMIN accounts can't be created through registration at all.
 * Finer permissions (club president, placement coordinator...) belong to the services that own them.
 */
public enum Role {
    STUDENT,
    FACULTY,
    ADMIN
}
