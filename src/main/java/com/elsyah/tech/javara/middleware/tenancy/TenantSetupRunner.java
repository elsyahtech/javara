package com.elsyah.tech.javara.middleware.tenancy;

import java.io.Console;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties;
import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties.ProvisioningMode;
import com.elsyah.tech.javara.service.tenancy.ExternalIdpInvitationService;
import com.elsyah.tech.javara.service.tenancy.TenantInvitationService;

/**
 * TenantSetupRunner is a component for setting up tenant information.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Component
@ConditionalOnProperty(name = "app.commands.tenant-setup", havingValue = "true")
public class TenantSetupRunner
        implements ApplicationRunner, ApplicationListener<ApplicationReadyEvent> {
    private final ObjectProvider<TenantInvitationService> tenantInvitationServices;
    private final ObjectProvider<ExternalIdpInvitationService> externalInvitationServices;
    private final ObjectProvider<ExternalIdpProperties> externalIdpProperties;
    private final TenantScopeService tenantScopeService;
    private final ConfigurableApplicationContext applicationContext;
    private boolean setupCompleted;

    public TenantSetupRunner(
            ObjectProvider<TenantInvitationService> tenantInvitationServices,
            ObjectProvider<ExternalIdpInvitationService> externalInvitationServices,
            ObjectProvider<ExternalIdpProperties> externalIdpProperties,
            TenantScopeService tenantScopeService,
            ConfigurableApplicationContext applicationContext) {
        this.tenantInvitationServices = tenantInvitationServices;
        this.externalInvitationServices = externalInvitationServices;
        this.externalIdpProperties = externalIdpProperties;
        this.tenantScopeService = tenantScopeService;
        this.applicationContext = applicationContext;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (!tenantScopeService.isSharedMode()) {
            throw new IllegalStateException(
                    "Tenant setup requires app.tenancy.mode=SHARED in config/application.yml.");
        }
        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException(
                    "Tenant setup requires an interactive terminal.");
        }

        console.printf("%s%n", "Create a tenant and invite its first tenant administrator.");
        String tenantKey = required(console, "Tenant key (lowercase, unique)");
        String displayName = required(console, "Tenant display name");
        TenantIdentityModel identityModel = choose(
                console,
                "Account identity model",
                TenantIdentityModel.class,
                TenantIdentityModel.GLOBAL);
        TenantRegistrationPolicy registrationPolicy = choose(
                console,
                "Member registration policy",
                TenantRegistrationPolicy.class,
                TenantRegistrationPolicy.ADMIN_INVITE);
        String administratorEmail = required(console, "Initial tenant administrator email");
        ExternalIdpProperties externalProperties = externalIdpProperties.getIfAvailable();
        java.util.UUID tenantId;
        if (externalProperties != null && externalProperties.enabled()) {
            List<ExternalIdpProperties.Provider> invitationProviders =
                    externalProperties.providers().stream()
                            .filter(provider -> provider.provisioningMode()
                                    == ProvisioningMode.INVITATION)
                            .toList();
            if (invitationProviders.isEmpty()) {
                throw new IllegalStateException(
                        "Tenant setup requires at least one external IdP provider with "
                                + "provisioning-mode=INVITATION.");
            }
            String providerId = chooseProvider(console, invitationProviders);
            ExternalIdpProperties.Provider provider = invitationProviders.stream()
                    .filter(candidate -> candidate.id().equals(providerId))
                    .findFirst()
                    .orElseThrow();
            tenantId = externalInvitationServices.getObject().provisionTenant(
                    tenantKey,
                    displayName,
                    identityModel,
                    registrationPolicy,
                    administratorEmail,
                    provider.issuerUri());
        } else {
            tenantId = tenantInvitationServices.getObject().provisionTenant(
                    tenantKey,
                    displayName,
                    identityModel,
                    registrationPolicy,
                    administratorEmail);
        }
        console.printf(
                "%nTenant '%s' was created (%s). An invitation was sent to %s.%n",
                tenantKey,
                tenantId,
                administratorEmail);
        console.printf(
                "Accept the invitation, then send X-Tenant-Key: %s with API requests.%n",
                tenantKey);
        setupCompleted = true;
    }

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        if (setupCompleted && event.getApplicationContext() == applicationContext) {
            applicationContext.close();
        }
    }

    private static String required(Console console, String label) {
        while (true) {
            String value = console.readLine("%s: ", label).strip();
            if (!value.isEmpty()) {
                return value;
            }
            console.printf("%s%n", "A value is required.");
        }
    }

    private static <T extends Enum<T>> T choose(
            Console console, String label, Class<T> choices, T defaultChoice) {
        while (true) {
            String value = console.readLine("%s [%s]: ", label, defaultChoice.name()).strip();
            if (value.isEmpty()) {
                return defaultChoice;
            }
            try {
                return Enum.valueOf(choices, value.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                console.printf(
                        "Choose one of: %s%n",
                        String.join(", ", java.util.Arrays.stream(choices.getEnumConstants())
                                .map(Enum::name)
                                .toList()));
            }
        }
    }

    private static String chooseProvider(
            Console console, List<ExternalIdpProperties.Provider> providers) {
        console.printf("%s%n", "Configured external IdP providers:");
        providers.forEach(provider -> console.printf(
                "  %s (%s)%n", provider.id(), provider.issuerUri()));
        while (true) {
            String providerId = required(console, "Invitation provider id");
            if (providers.stream().anyMatch(provider -> provider.id().equals(providerId))) {
                return providerId;
            }
            console.printf("%s%n", "Choose one of the configured invitation provider ids.");
        }
    }
}
