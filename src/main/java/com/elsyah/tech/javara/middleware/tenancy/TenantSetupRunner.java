package com.elsyah.tech.javara.middleware.tenancy;

import java.io.Console;
import java.util.Locale;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

import com.elsyah.tech.javara.service.tenancy.TenantInvitationService;

@Component
@ConditionalOnProperty(name = "app.commands.tenant-setup", havingValue = "true")
public class TenantSetupRunner
        implements ApplicationRunner, ApplicationListener<ApplicationReadyEvent> {
    private final TenantInvitationService tenantInvitationService;
    private final TenantScopeService tenantScopeService;
    private final ConfigurableApplicationContext applicationContext;
    private boolean setupCompleted;

    public TenantSetupRunner(
            TenantInvitationService tenantInvitationService,
            TenantScopeService tenantScopeService,
            ConfigurableApplicationContext applicationContext) {
        this.tenantInvitationService = tenantInvitationService;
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
        var tenantId = tenantInvitationService.provisionTenant(
                tenantKey,
                displayName,
                identityModel,
                registrationPolicy,
                administratorEmail);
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
}
