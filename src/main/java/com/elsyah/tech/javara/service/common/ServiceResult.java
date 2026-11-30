package com.elsyah.tech.javara.service.common;

import org.springframework.http.HttpStatus;

/**
 * ServiceResult is a generic class that encapsulates the result of a service operation.
 *
 * @param <T> the type of the data returned by the service
 * 
 * @author Elmansyah
 * @version 1.0.0
 * @since 2026-11-18
 * @contact https://www.linkedin.com/in/elmansyah
 */
public record ServiceResult<T>(T data, HttpStatus status, String message) {
    public boolean isError() {
        return status.isError();
    }
}