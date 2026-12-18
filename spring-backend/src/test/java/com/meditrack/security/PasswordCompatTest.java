package com.meditrack.security;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class PasswordCompatTest {
    /** Hash produced by passlib (CryptContext(schemes=["bcrypt"])) for "Test@1234". */
    private static final String PASSLIB_HASH = "$2b$12$QtOyojr5FNFZoaJ1knC64uAR1OBoUoGs/E3wTg4hXRkeYbuJEAp2K";

    @Test
    void springVerifiesPasslibHashes() {
        BCryptPasswordEncoder enc = new BCryptPasswordEncoder();
        assertTrue(enc.matches("Test@1234", PASSLIB_HASH));
        assertFalse(enc.matches("wrong-password", PASSLIB_HASH));
    }
}
