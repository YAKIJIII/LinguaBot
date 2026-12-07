package ru.linguabot.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TokenCodecTest {
    @Test void tokensHaveExpectedFormatAndHash() {
        String first = TokenCodec.generate(), second = TokenCodec.generate();
        assertTrue(TokenCodec.validFormat(first));
        assertTrue(TokenCodec.validFormat(second));
        assertNotEquals(first, second);
        assertFalse(TokenCodec.validFormat("invalid"));
        assertFalse(TokenCodec.validFormat(null));
        assertEquals(64, TokenCodec.hash(first).length());
        assertEquals(TokenCodec.hash(first), TokenCodec.hash(first));
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", TokenCodec.hash("abc"));
    }
}
