package com.elsyah.tech.javara.controller.security;

import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.elsyah.tech.javara.middleware.security.JwtKeyMaterial;

/**
 * JwtJwkSetController is a REST controller that exposes the JSON Web Key Set (JWKS) endpoint for JWT public keys.
 * This endpoint is used by clients to retrieve the public keys for verifying JWT signatures.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@RestController
@RequestMapping("/.well-known")
@ConditionalOnProperty(
        prefix = "app.security.jwt",
        name = "private-key-location")
public class JwtJwkSetController {
    private final JwtKeyMaterial keyMaterial;

    public JwtJwkSetController(JwtKeyMaterial keyMaterial) {
        this.keyMaterial = keyMaterial;
    }

    @GetMapping("/jwks.json")
    public Map<String, Object> jwks() {
        return keyMaterial.publicJwkSet().toJSONObject();
    }
}
