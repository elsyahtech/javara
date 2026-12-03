package com.elsyah.tech.javara.service.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialType;
import org.springframework.security.web.webauthn.api.ResidentKeyRequirement;
import org.springframework.security.web.webauthn.api.UserVerificationRequirement;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class WebAuthnOptionsJsonParserTests {
    private final JsonMapper objectMapper = JsonMapper.builder().build();

    @Test
    void readsCreationOptionsWithJacksonInternalValueWrappers() throws Exception {
        var options = WebAuthnOptionsJsonParser.readCreationOptions(
                objectMapper,
                """
                {
                  "rp": {"id": "localhost", "name": "Javara"},
                  "user": {
                    "id": {"bytes": "dXNlci1oYW5kbGU="},
                    "name": "user-id",
                    "displayName": "Test user"
                  },
                  "challenge": {"bytes": "Y2hhbGxlbmdl"},
                  "pubKeyCredParams": [
                    {"alg": {"value": -7}, "type": {"value": "public-key"}}
                  ],
                  "timeout": "PT5M",
                  "excludeCredentials": [],
                  "authenticatorSelection": {
                    "authenticatorAttachment": null,
                    "residentKey": {"value": "required"},
                    "userVerification": {"value": "required"}
                  },
                  "attestation": {"value": "none"},
                  "extensions": {
                    "inputs": [{"extensionId": "credProps", "input": true}]
                  }
                }
                """);

        assertEquals(Bytes.fromBase64("Y2hhbGxlbmdl"), options.getChallenge());
        assertEquals(Bytes.fromBase64("dXNlci1oYW5kbGU"), options.getUser().getId());
        assertEquals(Duration.ofMinutes(5), options.getTimeout());
        assertEquals(PublicKeyCredentialType.PUBLIC_KEY, options.getPubKeyCredParams().getFirst().getType());
        assertEquals(-7, options.getPubKeyCredParams().getFirst().getAlg().getValue());
        assertEquals(
                ResidentKeyRequirement.REQUIRED,
                options.getAuthenticatorSelection().getResidentKey());
        assertEquals(
                UserVerificationRequirement.REQUIRED,
                options.getAuthenticatorSelection().getUserVerification());
        assertNotNull(options.getExtensions());
        assertEquals("credProps", options.getExtensions().getInputs().getFirst().getExtensionId());
        assertEquals(
                true,
                ((JsonNode) options.getExtensions().getInputs().getFirst().getInput()).asBoolean());
    }

    @Test
    void readsRequestOptionsAndAllowedCredentialDescriptors() throws Exception {
        var options = WebAuthnOptionsJsonParser.readRequestOptions(
                objectMapper,
                """
                {
                  "challenge": "Y2hhbGxlbmdl",
                  "timeout": 300000,
                  "rpId": "localhost",
                  "allowCredentials": [
                    {
                      "type": "public-key",
                      "id": "Y3JlZGVudGlhbA",
                      "transports": ["internal", "hybrid"]
                    }
                  ],
                  "userVerification": "required",
                  "extensions": {}
                }
                """);

        assertEquals(Bytes.fromBase64("Y2hhbGxlbmdl"), options.getChallenge());
        assertEquals(Duration.ofMinutes(5), options.getTimeout());
        assertEquals("localhost", options.getRpId());
        assertEquals(1, options.getAllowCredentials().size());
        assertEquals(
                Bytes.fromBase64("Y3JlZGVudGlhbA"),
                options.getAllowCredentials().getFirst().getId());
        assertEquals(
                PublicKeyCredentialType.PUBLIC_KEY,
                options.getAllowCredentials().getFirst().getType());
        assertEquals(UserVerificationRequirement.REQUIRED, options.getUserVerification());
    }
}
