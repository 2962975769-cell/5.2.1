package com.noisemap.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class JwtTokenUtilTest {

    @InjectMocks
    private JwtTokenUtil jwtTokenUtil;

    private final String testSecret = "TestSecretKeyForJWTTokenGeneration2026VeryLongSecretKeyToMeetMinimumRequirements";
    private final Long testUserId = 1L;
    private final String testUsername = "testuser";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(jwtTokenUtil, "secret", testSecret);
        ReflectionTestUtils.setField(jwtTokenUtil, "accessTokenExpiration", 3600000L);
        ReflectionTestUtils.setField(jwtTokenUtil, "refreshTokenExpiration", 604800000L);
    }

    @Test
    void testGenerateAccessToken() {
        String token = jwtTokenUtil.generateAccessToken(testUserId, testUsername);
        
        assertNotNull(token, "Access token should not be null");
        assertFalse(token.isEmpty(), "Access token should not be empty");
    }

    @Test
    void testGenerateRefreshToken() {
        String token = jwtTokenUtil.generateRefreshToken(testUserId, testUsername);
        
        assertNotNull(token, "Refresh token should not be null");
        assertFalse(token.isEmpty(), "Refresh token should not be empty");
    }

    @Test
    void testExtractUsername() {
        String token = jwtTokenUtil.generateAccessToken(testUserId, testUsername);
        String extractedUsername = jwtTokenUtil.extractUsername(token);
        
        assertEquals(testUsername, extractedUsername, "Extracted username should match");
    }

    @Test
    void testExtractUserId() {
        String token = jwtTokenUtil.generateAccessToken(testUserId, testUsername);
        Long extractedUserId = jwtTokenUtil.extractUserId(token);
        
        assertEquals(testUserId, extractedUserId, "Extracted user ID should match");
    }

    @Test
    void testExtractTokenType_AccessToken() {
        String token = jwtTokenUtil.generateAccessToken(testUserId, testUsername);
        String tokenType = jwtTokenUtil.extractTokenType(token);
        
        assertEquals("access", tokenType, "Token type should be 'access'");
    }

    @Test
    void testExtractTokenType_RefreshToken() {
        String token = jwtTokenUtil.generateRefreshToken(testUserId, testUsername);
        String tokenType = jwtTokenUtil.extractTokenType(token);
        
        assertEquals("refresh", tokenType, "Token type should be 'refresh'");
    }

    @Test
    void testValidateAccessToken_ValidToken() {
        String token = jwtTokenUtil.generateAccessToken(testUserId, testUsername);
        boolean isValid = jwtTokenUtil.validateAccessToken(token, testUsername);
        
        assertTrue(isValid, "Valid access token should be validated");
    }

    @Test
    void testValidateAccessToken_InvalidUsername() {
        String token = jwtTokenUtil.generateAccessToken(testUserId, testUsername);
        boolean isValid = jwtTokenUtil.validateAccessToken(token, "differentuser");
        
        assertFalse(isValid, "Token with different username should not be valid");
    }

    @Test
    void testValidateRefreshToken_ValidToken() {
        String token = jwtTokenUtil.generateRefreshToken(testUserId, testUsername);
        boolean isValid = jwtTokenUtil.validateRefreshToken(token, testUsername);
        
        assertTrue(isValid, "Valid refresh token should be validated");
    }

    @Test
    void testIsTokenExpired_NewToken() {
        String token = jwtTokenUtil.generateAccessToken(testUserId, testUsername);
        boolean isExpired = jwtTokenUtil.isTokenExpired(token);
        
        assertFalse(isExpired, "New token should not be expired");
    }

    @Test
    void testGetAccessTokenExpiration() {
        Long expiration = jwtTokenUtil.getAccessTokenExpiration();
        assertEquals(3600000L, expiration, "Access token expiration should be 3600000ms");
    }

    @Test
    void testGetRefreshTokenExpiration() {
        Long expiration = jwtTokenUtil.getRefreshTokenExpiration();
        assertEquals(604800000L, expiration, "Refresh token expiration should be 604800000ms");
    }

    @Test
    void testRefreshAccessToken_ValidToken() {
        String refreshToken = jwtTokenUtil.generateRefreshToken(testUserId, testUsername);
        Map<String, String> newTokens = jwtTokenUtil.refreshAccessToken(refreshToken, testUsername);
        
        assertNotNull(newTokens, "New tokens should not be null");
        assertTrue(newTokens.containsKey("accessToken"), "Should contain access token");
        assertTrue(newTokens.containsKey("refreshToken"), "Should contain refresh token");
        
        String newAccessToken = newTokens.get("accessToken");
        String newRefreshToken = newTokens.get("refreshToken");
        
        assertNotNull(newAccessToken, "New access token should not be null");
        assertNotNull(newRefreshToken, "New refresh token should not be null");
        assertNotEquals(refreshToken, newRefreshToken, "New refresh token should be different");
    }

    @Test
    void testRefreshAccessToken_InvalidToken() {
        assertThrows(IllegalArgumentException.class, () -> {
            jwtTokenUtil.refreshAccessToken("invalidToken", testUsername);
        }, "Invalid token should throw exception");
    }
}
