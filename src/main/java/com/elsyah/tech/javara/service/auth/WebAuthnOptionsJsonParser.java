package com.elsyah.tech.javara.service.auth;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.security.web.webauthn.api.AttestationConveyancePreference;
import org.springframework.security.web.webauthn.api.AuthenticationExtensionsClientInput;
import org.springframework.security.web.webauthn.api.AuthenticatorAttachment;
import org.springframework.security.web.webauthn.api.AuthenticatorSelectionCriteria;
import org.springframework.security.web.webauthn.api.AuthenticatorTransport;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.ImmutableAuthenticationExtensionsClientInput;
import org.springframework.security.web.webauthn.api.ImmutableAuthenticationExtensionsClientInputs;
import org.springframework.security.web.webauthn.api.ImmutablePublicKeyCredentialUserEntity;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialCreationOptions;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialDescriptor;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialParameters;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialRequestOptions;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialRpEntity;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialType;
import org.springframework.security.web.webauthn.api.ResidentKeyRequirement;
import org.springframework.security.web.webauthn.api.UserVerificationRequirement;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

final class WebAuthnOptionsJsonParser {
    private WebAuthnOptionsJsonParser() {}

    static PublicKeyCredentialCreationOptions readCreationOptions(
            ObjectMapper objectMapper, String optionsJson) throws JacksonException {
        JsonNode options = readObject(objectMapper, optionsJson);
        JsonNode rp = requiredObject(options, "rp");
        JsonNode user = requiredObject(options, "user");

        List<PublicKeyCredentialParameters> parameters = new ArrayList<>();
        for (JsonNode parameter : requiredArray(options, "pubKeyCredParams")) {
            String type = requiredText(parameter, "type");
            if (!PublicKeyCredentialType.PUBLIC_KEY.equals(PublicKeyCredentialType.valueOf(type))) {
                throw new IllegalArgumentException("Unsupported WebAuthn credential type");
            }
            parameters.add(credentialParameter(requiredLong(parameter, "alg")));
        }

        var builder = PublicKeyCredentialCreationOptions.builder()
                .rp(PublicKeyCredentialRpEntity.builder()
                        .id(requiredText(rp, "id"))
                        .name(requiredText(rp, "name"))
                        .build())
                .user(ImmutablePublicKeyCredentialUserEntity.builder()
                        .id(requiredBytes(user, "id"))
                        .name(requiredText(user, "name"))
                        .displayName(optionalText(user, "displayName"))
                        .build())
                .challenge(requiredBytes(options, "challenge"))
                .pubKeyCredParams(parameters)
                .excludeCredentials(readDescriptors(options.get("excludeCredentials")));

        JsonNode timeout = options.get("timeout");
        if (timeout != null && !timeout.isNull()) {
            builder.timeout(readDuration(timeout));
        }

        JsonNode selection = options.get("authenticatorSelection");
        if (selection != null && !selection.isNull()) {
            builder.authenticatorSelection(AuthenticatorSelectionCriteria.builder()
                    .authenticatorAttachment(optionalEnum(
                            selection, "authenticatorAttachment", AuthenticatorAttachment::valueOf))
                    .residentKey(optionalEnum(
                            selection, "residentKey", ResidentKeyRequirement::valueOf))
                    .userVerification(optionalUserVerification(selection, "userVerification"))
                    .build());
        }

        JsonNode attestation = options.get("attestation");
        if (attestation != null && !attestation.isNull()) {
            builder.attestation(AttestationConveyancePreference.valueOf(readText(attestation)));
        }

        JsonNode extensions = options.get("extensions");
        if (extensions != null && !extensions.isNull()) {
            builder.extensions(readExtensions(extensions));
        }

        return builder.build();
    }

    static PublicKeyCredentialRequestOptions readRequestOptions(
            ObjectMapper objectMapper, String optionsJson) throws JacksonException {
        JsonNode options = readObject(objectMapper, optionsJson);
        var builder = PublicKeyCredentialRequestOptions.builder()
                .challenge(requiredBytes(options, "challenge"))
                .rpId(requiredText(options, "rpId"))
                .allowCredentials(readDescriptors(options.get("allowCredentials")));

        JsonNode timeout = options.get("timeout");
        if (timeout != null && !timeout.isNull()) {
            builder.timeout(readDuration(timeout));
        }

        UserVerificationRequirement userVerification =
                optionalUserVerification(options, "userVerification");
        if (userVerification != null) {
            builder.userVerification(userVerification);
        }

        JsonNode extensions = options.get("extensions");
        if (extensions != null && !extensions.isNull()) {
            builder.extensions(readExtensions(extensions));
        }

        return builder.build();
    }

    private static JsonNode readObject(ObjectMapper objectMapper, String json)
            throws JacksonException {
        JsonNode value = objectMapper.readTree(json);
        if (value == null || !value.isObject()) {
            throw new IllegalArgumentException("WebAuthn options must be a JSON object");
        }
        return value;
    }

    private static JsonNode requiredObject(JsonNode value, String fieldName) {
        JsonNode field = required(value, fieldName);
        if (!field.isObject()) {
            throw new IllegalArgumentException("WebAuthn field must be an object: " + fieldName);
        }
        return field;
    }

    private static List<JsonNode> requiredArray(JsonNode value, String fieldName) {
        JsonNode field = required(value, fieldName);
        if (!field.isArray()) {
            throw new IllegalArgumentException("WebAuthn field must be an array: " + fieldName);
        }
        List<JsonNode> items = new ArrayList<>();
        for (JsonNode item : field) {
            items.add(item);
        }
        return items;
    }

    private static JsonNode required(JsonNode value, String fieldName) {
        JsonNode field = value.get(fieldName);
        if (field == null || field.isNull()) {
            throw new IllegalArgumentException("Missing WebAuthn field: " + fieldName);
        }
        return field;
    }

    private static String requiredText(JsonNode value, String fieldName) {
        return readText(required(value, fieldName));
    }

    private static String optionalText(JsonNode value, String fieldName) {
        JsonNode field = value.get(fieldName);
        return field == null || field.isNull() ? null : readText(field);
    }

    private static String readText(JsonNode value) {
        if (value.isObject() && value.size() == 1 && value.has("value")) {
            value = value.get("value");
        }
        if (!value.isString()) {
            throw new IllegalArgumentException("WebAuthn value must be text");
        }
        return value.asText();
    }

    private static long requiredLong(JsonNode value, String fieldName) {
        JsonNode field = required(value, fieldName);
        if (field.isObject() && field.size() == 1 && field.has("value")) {
            field = field.get("value");
        }
        if (!field.isNumber()) {
            throw new IllegalArgumentException("WebAuthn value must be a number: " + fieldName);
        }
        return field.asLong();
    }

    private static Bytes requiredBytes(JsonNode value, String fieldName) {
        JsonNode field = required(value, fieldName);
        if (field.isObject() && field.size() == 1 && field.has("bytes")) {
            field = field.get("bytes");
        }
        String encoded = readText(field).replace('+', '-').replace('/', '_').replace("=", "");
        return Bytes.fromBase64(encoded);
    }

    private static Duration readDuration(JsonNode value) {
        if (value.isNumber()) {
            return Duration.ofMillis(value.asLong());
        }
        if (value.isString()) {
            return Duration.parse(value.asText());
        }
        throw new IllegalArgumentException("WebAuthn timeout must be milliseconds or ISO-8601 text");
    }

    private static <T> T optionalEnum(
            JsonNode value, String fieldName, java.util.function.Function<String, T> converter) {
        String text = optionalText(value, fieldName);
        return text == null ? null : converter.apply(text);
    }

    private static UserVerificationRequirement optionalUserVerification(
            JsonNode value, String fieldName) {
        String requirement = optionalText(value, fieldName);
        if (requirement == null) {
            return null;
        }
        return switch (requirement) {
            case "discouraged" -> UserVerificationRequirement.DISCOURAGED;
            case "preferred" -> UserVerificationRequirement.PREFERRED;
            case "required" -> UserVerificationRequirement.REQUIRED;
            default -> throw new IllegalArgumentException("Unknown user verification requirement");
        };
    }

    private static PublicKeyCredentialParameters credentialParameter(long algorithm) {
        return switch ((int) algorithm) {
            case -8 -> PublicKeyCredentialParameters.EdDSA;
            case -7 -> PublicKeyCredentialParameters.ES256;
            case -35 -> PublicKeyCredentialParameters.ES384;
            case -36 -> PublicKeyCredentialParameters.ES512;
            case -257 -> PublicKeyCredentialParameters.RS256;
            case -258 -> PublicKeyCredentialParameters.RS384;
            case -259 -> PublicKeyCredentialParameters.RS512;
            case -65535 -> PublicKeyCredentialParameters.RS1;
            default -> throw new IllegalArgumentException("Unknown WebAuthn COSE algorithm");
        };
    }

    private static List<PublicKeyCredentialDescriptor> readDescriptors(JsonNode value) {
        if (value == null || value.isNull()) {
            return List.of();
        }
        if (!value.isArray()) {
            throw new IllegalArgumentException("WebAuthn credentials must be an array");
        }
        List<PublicKeyCredentialDescriptor> descriptors = new ArrayList<>();
        for (JsonNode descriptor : value) {
            var builder = PublicKeyCredentialDescriptor.builder()
                    .type(PublicKeyCredentialType.valueOf(requiredText(descriptor, "type")))
                    .id(requiredBytes(descriptor, "id"));
            JsonNode transports = descriptor.get("transports");
            if (transports != null && !transports.isNull()) {
                if (!transports.isArray()) {
                    throw new IllegalArgumentException("WebAuthn transports must be an array");
                }
                Set<AuthenticatorTransport> parsedTransports = new LinkedHashSet<>();
                for (JsonNode transport : transports) {
                    parsedTransports.add(AuthenticatorTransport.valueOf(readText(transport)));
                }
                builder.transports(parsedTransports);
            }
            descriptors.add(builder.build());
        }
        return descriptors;
    }

    @SuppressWarnings("rawtypes")
    private static ImmutableAuthenticationExtensionsClientInputs readExtensions(JsonNode value) {
        List<AuthenticationExtensionsClientInput> inputs = new ArrayList<>();
        JsonNode entries = value.get("inputs");
        if (entries != null && !entries.isNull()) {
            if (!entries.isArray()) {
                throw new IllegalArgumentException("WebAuthn extension inputs must be an array");
            }
            for (JsonNode entry : entries) {
                inputs.add(new ImmutableAuthenticationExtensionsClientInput<>(
                        requiredText(entry, "extensionId"),
                        required(entry, "input")));
            }
        } else {
            for (Map.Entry<String, JsonNode> entry : value.properties()) {
                inputs.add(new ImmutableAuthenticationExtensionsClientInput<>(
                        entry.getKey(), entry.getValue()));
            }
        }
        return new ImmutableAuthenticationExtensionsClientInputs(inputs);
    }
}
