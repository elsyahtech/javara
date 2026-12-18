package com.elsyah.tech.javara.core.service;

import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.elsyah.tech.javara.core.service.ServiceResult;

class ServiceResultUnitTests {
    @Test
    void requiresAStatus() {
        assertThrows(NullPointerException.class,
                () -> new ServiceResult<>(null, null, "missing status"));
    }

    @Test
    void rejectsRedirectStatuses() {
        assertThrows(IllegalArgumentException.class,
                () -> new ServiceResult<>(null, HttpStatus.FOUND, "redirect"));
    }
}
