package com.elsyah.tech.javara.request.user;

import com.fasterxml.jackson.annotation.JsonSetter;

import jakarta.validation.constraints.Null;

/**
 * Request for updating a user's active status.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2024-06-15
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public class UserUpdateRequest {
    private String email;
    private Boolean isActive;
    @Null(message = "Use the dedicated password-change endpoint")
    private String password;
    private boolean emailProvided;

    public UserUpdateRequest() {}

    public UserUpdateRequest(String email, Boolean isActive) {
        this(email, isActive, null);
    }

    public UserUpdateRequest(String email, Boolean isActive, String password) {
        this.email = email;
        this.isActive = isActive;
        this.password = password;
        this.emailProvided = email != null;
    }

    @JsonSetter("email")
    public void setEmail(String email) {
        this.email = email;
        this.emailProvided = true;
    }

    public void setIsActive(Boolean isActive) {
        this.isActive = isActive;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String email() {
        return email;
    }

    public Boolean isActive() {
        return isActive;
    }

    public String password() {
        return password;
    }

    public boolean emailProvided() {
        return emailProvided;
    }
}
