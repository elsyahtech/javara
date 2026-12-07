package com.elsyah.tech.javara.service.email;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import com.elsyah.tech.javara.middleware.config.ApplicationBrandingProperties;
import com.elsyah.tech.javara.middleware.config.ApplicationIdentityProperties;
import com.elsyah.tech.javara.middleware.email.EmailSettings;

/**
 * Service for sending email notifications.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Service
public class EmailNotificationService {
    private static final Logger LOGGER =
            LoggerFactory.getLogger(EmailNotificationService.class);

    private final EmailSettings settings;
    private final ApplicationEventPublisher eventPublisher;
    private final ApplicationIdentityProperties applicationIdentity;
    private final ApplicationBrandingProperties branding;

    public EmailNotificationService(
            EmailSettings settings,
            ApplicationEventPublisher eventPublisher,
            ApplicationIdentityProperties applicationIdentity,
            ApplicationBrandingProperties branding) {
        this.settings = settings;
        this.eventPublisher = eventPublisher;
        this.applicationIdentity = applicationIdentity;
        this.branding = branding;
    }

    public boolean isEnabled() {
        return settings.enabled();
    }

    public void registrationVerification(String recipient, String rawToken) {
        verification(
                EmailEventType.REGISTRATION_VERIFICATION,
                recipient,
                rawToken,
                "Verify your " + applicationIdentity.name() + " email address",
                "Verify your email address to activate your "
                        + applicationIdentity.name() + " account:");
    }

    public void registrationAlreadyExists(String recipient) {
        publish(
                EmailEventType.REGISTRATION_ALREADY_EXISTS,
                recipient,
                "Registration request for " + applicationIdentity.name(),
                "We received a request to register an account with this email address, "
                        + "but an account is already registered here. No new account was "
                        + "created and no account details or credentials were changed."
                        + "\n\nIf this is your account, sign in or use the password recovery "
                        + "option. If you cannot access your account, contact your administrator."
                        + "\n\nIf you did not make this request, you can ignore this message. "
                        + "We will never ask you to share your password or verification code.");
    }

    public void registrationPendingVerification(String recipient) {
        publish(
                EmailEventType.REGISTRATION_PENDING_VERIFICATION,
                recipient,
                "Email verification pending for " + applicationIdentity.name(),
                "We received another request to register an account with this email address. "
                        + "A registration is already waiting for email verification, so no "
                        + "new account was created and no account details or credentials were "
                        + "changed."
                        + "\n\nUse the most recent registration verification email to continue. "
                        + "If that link has expired or you cannot find the message, request a "
                        + "new verification email."
                        + "\n\nIf you did not make this request, you can ignore this message. "
                        + "We will never ask you to share your password or verification code.");
    }

    public void tenantInvitation(
            String recipient, String tenantName, String roleKey, String rawToken, Duration tokenTtl) {
        tenantInvitation(
                recipient,
                tenantName,
                roleKey,
                rawToken,
                tokenTtl,
                "/api/v1/auth/invitations/accept",
                "");
    }

    public void externalIdentityInvitation(
            String recipient, String tenantName, String roleKey, String rawToken, Duration tokenTtl) {
        tenantInvitation(
                recipient,
                tenantName,
                roleKey,
                rawToken,
                tokenTtl,
                "/api/v1/external/invitations/accept",
                "\n\nFirst sign in with the configured identity provider. Then send "
                        + "its access token as a Bearer token when accepting. The token must "
                        + "contain the invited email and a true value in the configured "
                        + "verified-email claim.");
    }

    public void externalIdentityRecoveryInvitation(
            String recipient, String tenantName, String rawToken, Duration tokenTtl) {
        publish(
                EmailEventType.TENANT_INVITATION,
                recipient,
                "Recover your access to " + tenantName,
                "A tenant administrator requested recovery of your external sign-in for "
                        + tenantName + ". This invitation restores only your external identity "
                        + "link; your account, tenant membership, and roles are unchanged. "
                        + "A local password will not be created or restored."
                        + "\n\nFirst sign in with the configured identity provider. Then send "
                        + "its access token as a Bearer token with this single-use token to POST "
                        + settings.publicBaseUrl()
                        + "/api/v1/external/invitations/accept:\n"
                        + rawToken
                        + "\n\nThe access token must contain your verified email address."
                        + "\n\nThis recovery invitation expires in " + tokenTtl
                        + ". If you did not request it, contact your administrator.");
    }

    private void tenantInvitation(
            String recipient,
            String tenantName,
            String roleKey,
            String rawToken,
            Duration tokenTtl,
            String acceptancePath,
            String acceptanceInstructions) {
        publish(
                EmailEventType.TENANT_INVITATION,
                recipient,
                "Invitation to join " + tenantName,
                "You have been invited to join " + tenantName + " as " + roleKey + "."
                        + "\n\nUse this single-use token with POST "
                        + settings.publicBaseUrl()
                        + acceptancePath + " to accept the invitation:\n"
                        + rawToken
                        + acceptanceInstructions
                        + "\n\nThe invitation expires in " + tokenTtl + "."
                        + "\n\nIf you did not expect this invitation, you can ignore this message.");
    }

    public void emailChangeVerification(String recipient, String rawToken) {
        verification(
                EmailEventType.EMAIL_CHANGE_VERIFICATION,
                recipient,
                rawToken,
                "Confirm your " + applicationIdentity.name() + " email change",
                "Confirm this email address to complete your "
                        + applicationIdentity.name() + " email change:");
    }

    public void passwordChanged(String recipient) {
        publish(
                EmailEventType.PASSWORD_CHANGED,
                recipient,
                applicationIdentity.name() + " password changed",
                "Your " + applicationIdentity.name()
                        + " password was changed. If you did not make this change, "
                        + "contact your administrator immediately.");
    }

    public void passwordResetLink(
            String recipient, String rawToken, boolean supportAuthorized, Duration tokenTtl) {
        String encodedToken = URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
        String resetUrl = settings.publicBaseUrl()
                + "/api/v1/auth/password/reset?token="
                + encodedToken;
        EmailEventType type = supportAuthorized
                ? EmailEventType.PASSWORD_RESET_SUPPORT_AUTHORIZED
                : EmailEventType.PASSWORD_RESET_REQUESTED;
        String subject = supportAuthorized
                ? applicationIdentity.name() + " account recovery authorized"
                : "Reset your " + applicationIdentity.name() + " password";
        String message = supportAuthorized
                ? "Support has authorized recovery for your "
                        + applicationIdentity.name() + " account."
                : "A password reset was requested for your "
                        + applicationIdentity.name() + " account.";
        publish(
                type,
                recipient,
                subject,
                message + "\n\nChoose a new password using this single-use link:\n"
                        + resetUrl + "\n\nThe link expires in " + tokenTtl
                        + ". If you did not expect this request, contact your administrator.");
    }

    public void emergencyPasswordResetNotice(String recipient, String adminMessage) {
        publish(
                EmailEventType.EMERGENCY_PASSWORD_RESET,
                recipient,
                applicationIdentity.name() + " security alert: password reset",
                applicationIdentity.name()
                        + " has invalidated your password and terminated all active sessions. "
                        + "Sign-in is blocked until support verifies your identity and "
                        + "authorizes account recovery.\n\n"
                        + "Message from your administrator:\n"
                        + adminMessage
                        + "\n\nIf you did not expect this action, contact support using "
                        + "a trusted contact channel.");
    }

    public void mfaRecoveryLink(String recipient, String rawToken, Duration tokenTtl) {
        String encodedToken = URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
        String recoveryUrl = settings.publicBaseUrl()
                + "/api/v1/auth/mfa/recovery?token="
                + encodedToken;
        publish(
                EmailEventType.MFA_RECOVERY_LINK,
                recipient,
                applicationIdentity.name() + " MFA recovery authorized",
                "Support authorized recovery for your " + applicationIdentity.name()
                        + " account. Use this single-use link to reset your enrolled MFA "
                        + "factors:\n\n"
                        + recoveryUrl
                        + "\n\nThe link expires in " + tokenTtl
                        + ". After using it, you must enroll an MFA method at your next sign-in. "
                        + "If you did not expect this request, contact support using a trusted "
                        + "channel.");
    }

    public void mfaRecoveryAdminResetNotice(String recipient) {
        publish(
                EmailEventType.MFA_RECOVERY_ADMIN_RESET,
                recipient,
                applicationIdentity.name() + " security alert: MFA recovery",
                "An administrator reset the MFA factors on your "
                        + applicationIdentity.name()
                        + " account and revoked all active sessions. You must enroll an MFA "
                        + "method at your next sign-in. If you did not expect this action, "
                        + "contact support using a trusted channel.");
    }

    public void mfaRecoveryCompletedNotice(String recipient) {
        publish(
                EmailEventType.MFA_RECOVERY_COMPLETED,
                recipient,
                applicationIdentity.name() + " security alert: MFA recovery",
                "Your " + applicationIdentity.name()
                        + " account's MFA factors were reset using an authorized recovery link. "
                        + "All active sessions were revoked and MFA enrollment is required at "
                        + "your next sign-in. If you did not make this change, contact support "
                        + "using a trusted channel.");
    }

    public void emailChanged(String recipient) {
        publish(
                EmailEventType.EMAIL_CHANGED,
                recipient,
                applicationIdentity.name() + " email address changed",
                "Your " + applicationIdentity.name()
                        + " account email address was changed. If you did not make this "
                        + "change, contact your administrator immediately.");
    }

    public void newSession(String recipient) {
        publish(
                EmailEventType.NEW_SESSION,
                recipient,
                "New " + applicationIdentity.name() + " sign-in",
                "A new " + applicationIdentity.name()
                        + " session was created for your account. If you did not sign in, "
                        + "change your password and contact your administrator.");
    }

    public void suspiciousAuthentication(String recipient, String detail) {
        publish(
                EmailEventType.SUSPICIOUS_AUTHENTICATION,
                recipient,
                applicationIdentity.name() + " security alert: sign-in activity",
                detail + "\n\nIf you do not recognize this activity, change your password "
                        + "and contact your administrator using a trusted channel.");
    }

    public void securitySettingsChanged(String recipient, String detail) {
        publish(
                EmailEventType.SECURITY_SETTINGS_CHANGED,
                recipient,
                applicationIdentity.name() + " security settings changed",
                "A security setting was changed for your " + applicationIdentity.name()
                        + " account: " + detail
                        + ". If you did not make this change, contact your administrator "
                        + "using a trusted channel.");
    }

    public void mfaSignInCode(String recipient, String code, Duration tokenTtl) {
        mfaOneTimeCode(
                recipient,
                code,
                tokenTtl,
                "Your " + applicationIdentity.name() + " sign-in verification code",
                "Use this one-time code to complete sign-in to your "
                        + applicationIdentity.name() + " account: ",
                "If you did not try to sign in, you can ignore this message.");
    }

    public void mfaEnrollmentCode(String recipient, String code, Duration tokenTtl) {
        mfaOneTimeCode(
                recipient,
                code,
                tokenTtl,
                "Your " + applicationIdentity.name() + " MFA enrollment code",
                "Use this one-time code to enroll email OTP MFA for your "
                        + applicationIdentity.name() + " account: ",
                "This code is only for MFA setup and cannot be used to sign in. "
                        + "If you did not request this change, you can ignore this message.");
    }

    private void mfaOneTimeCode(
            String recipient,
            String code,
            Duration tokenTtl,
            String subject,
            String instruction,
            String purposeNotice) {
        publish(
                EmailEventType.MFA_ONE_TIME_CODE,
                recipient,
                subject,
                instruction
                        + code
                        + "\n\nThe code expires in "
                        + tokenTtl
                        + ". No one from " + applicationIdentity.name()
                        + " will ever ask you to share this code. Do not share it with anyone, "
                        + "including anyone claiming to be support.\n\n"
                        + purposeNotice);
    }

    private void verification(
            EmailEventType type,
            String recipient,
            String rawToken,
            String subject,
            String introduction) {
        String encodedToken = URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
        String verificationUrl = settings.publicBaseUrl()
                + "/api/v1/auth/email/verify?token="
                + encodedToken;
        publish(type, recipient, subject, introduction + "\n\n" + verificationUrl
                + "\n\nThis single-use link expires in "
                + settings.verificationTokenTtl()
                + ". If you did not request this, ignore this message.");
    }

    private void publish(
            EmailEventType type,
            String recipient,
            String subject,
            String body) {
        if (!settings.enabled()) {
            LOGGER.warn("Email event {} was not queued because email delivery is disabled", type);
            return;
        }
        String attribution = branding.poweredBy().isBlank()
                ? ""
                : "\n\nPowered by " + branding.poweredBy();
        eventPublisher.publishEvent(
                new EmailMessageEvent(type, recipient, subject, body + attribution));
    }
}
