package ru.mirea.railway.api.security;

/** Имена claims в access-токене. */
public final class TokenClaims {

    public static final String EMAIL = "email";
    public static final String ROLES = "roles";
    public static final String PASSENGER_ID = "pid";

    private TokenClaims() {
    }
}
