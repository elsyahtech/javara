package com.elsyah.tech.javara.controller.auth;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.elsyah.tech.javara.request.auth.CreateServiceClientRequest;
import com.elsyah.tech.javara.request.auth.UpdateServiceClientRequest;
import com.elsyah.tech.javara.response.common.ApiResponse;
import com.elsyah.tech.javara.response.auth.ProvisionedServiceClientResponse;
import com.elsyah.tech.javara.response.auth.ServiceClientSummaryResponse;
import com.elsyah.tech.javara.service.auth.ServiceClientService;

/**
 * ServiceClientController is a REST controller that handles service client management.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@RestController
@RequestMapping("/api/v1/service-clients")
@ConditionalOnProperty(
        prefix = "app.security.service-auth",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true)
public class ServiceClientController {
    private final ServiceClientService service;

    public ServiceClientController(ServiceClientService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('service-clients:manage')")
    public ResponseEntity<ApiResponse<List<ServiceClientSummaryResponse>>> findAll(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        if (page < 0) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.failure(HttpStatus.BAD_REQUEST, "Page must be zero or greater"));
        }
        if (size < 1 || size > 100) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.failure(
                            HttpStatus.BAD_REQUEST,
                            "Page size must be between 1 and 100"));
        }

        Page<ServiceClientSummaryResponse> clientsPage = service.findAll(PageRequest.of(page, size));
        List<ServiceClientSummaryResponse> data = clientsPage.getContent();
        ApiResponse<List<ServiceClientSummaryResponse>> response = ApiResponse
                .success(HttpStatus.OK, "Service clients retrieved successfully", data)
                .withField("count", data.size())
                .withField("page", clientsPage.getNumber())
                .withField("size", clientsPage.getSize())
                .withField("totalElements", clientsPage.getTotalElements())
                .withField("totalPages", clientsPage.getTotalPages())
                .withField("hasNext", clientsPage.hasNext())
                .withField("hasPrevious", clientsPage.hasPrevious());
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{clientId}")
    @PreAuthorize("hasAuthority('service-clients:manage')")
    public ApiResponse<ServiceClientSummaryResponse> update(
            @PathVariable String clientId,
            @Valid @RequestBody UpdateServiceClientRequest request) {
        return ApiResponse.success(
                HttpStatus.OK,
                "Service client updated successfully",
                service.update(clientId, request));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('service-clients:manage')")
    public ResponseEntity<ApiResponse<ProvisionedServiceClientResponse>> provision(
            @Valid @RequestBody CreateServiceClientRequest request) {
        ProvisionedServiceClientResponse client = service.provision(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED, "Service client provisioned", client));
    }

    @PostMapping("/{clientId}/rotate")
    @PreAuthorize("hasAuthority('service-clients:manage')")
    public ApiResponse<ProvisionedServiceClientResponse> rotate(@PathVariable String clientId) {
        return ApiResponse.success(
                HttpStatus.OK,
                "Service client secret rotated; store the new secret now",
                service.rotate(clientId));
    }

    @DeleteMapping("/{clientId}")
    @PreAuthorize("hasAuthority('service-clients:manage')")
    public ApiResponse<Void> revoke(@PathVariable String clientId) {
        service.revoke(clientId);
        return ApiResponse.success(
                HttpStatus.OK,
                "Service client revoked successfully",
                null);
    }
}
