package com.elsyah.tech.javara.core.service.bootstrap;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.elsyah.tech.javara.core.config.JavaraProperties;
import com.elsyah.tech.javara.core.entity.authorization.MembershipRoleAssignmentEntity;
import com.elsyah.tech.javara.core.entity.authorization.PlatformAdministratorEntity;
import com.elsyah.tech.javara.core.entity.authorization.TenantRoleEntity;
import com.elsyah.tech.javara.core.entity.identity.UserAccountEntity;
import com.elsyah.tech.javara.core.entity.installation.InstallationSettingEntity;
import com.elsyah.tech.javara.core.entity.tenancy.TenantEntity;
import com.elsyah.tech.javara.core.entity.tenancy.TenantMembershipEntity;
import com.elsyah.tech.javara.core.repository.authorization.MembershipRoleAssignmentRepository;
import com.elsyah.tech.javara.core.repository.authorization.PlatformAdministratorRepository;
import com.elsyah.tech.javara.core.repository.authorization.TenantRoleRepository;
import com.elsyah.tech.javara.core.repository.identity.UserAccountRepository;
import com.elsyah.tech.javara.core.repository.installation.InstallationSettingRepository;
import com.elsyah.tech.javara.core.repository.tenancy.TenantMembershipRepository;
import com.elsyah.tech.javara.core.repository.tenancy.TenantRepository;

@Service
public class InstallationBootstrapService {

	private final JdbcTemplate jdbcTemplate;
	private final InstallationSettingRepository installationSettingRepository;
	private final UserAccountRepository userAccountRepository;
	private final PlatformAdministratorRepository platformAdministratorRepository;
	private final TenantRepository tenantRepository;
	private final TenantMembershipRepository tenantMembershipRepository;
	private final TenantRoleRepository tenantRoleRepository;
	private final MembershipRoleAssignmentRepository membershipRoleAssignmentRepository;

	public InstallationBootstrapService(
			JdbcTemplate jdbcTemplate,
			InstallationSettingRepository installationSettingRepository,
			UserAccountRepository userAccountRepository,
			PlatformAdministratorRepository platformAdministratorRepository,
			TenantRepository tenantRepository,
			TenantMembershipRepository tenantMembershipRepository,
			TenantRoleRepository tenantRoleRepository,
			MembershipRoleAssignmentRepository membershipRoleAssignmentRepository) {
		this.jdbcTemplate = jdbcTemplate;
		this.installationSettingRepository = installationSettingRepository;
		this.userAccountRepository = userAccountRepository;
		this.platformAdministratorRepository = platformAdministratorRepository;
		this.tenantRepository = tenantRepository;
		this.tenantMembershipRepository = tenantMembershipRepository;
		this.tenantRoleRepository = tenantRoleRepository;
		this.membershipRoleAssignmentRepository = membershipRoleAssignmentRepository;
	}

	@Transactional
	public InitializationResult initialize(BootstrapCommand command) {
		if (installationSettingRepository.existsById(InstallationSettingEntity.SINGLETON_ID)) {
			return InitializationResult.ALREADY_INITIALIZED;
		}

		validate(command);
		int inserted = jdbcTemplate.update("""
				INSERT INTO javara_installation_settings (
				    settings_id, tenancy_mode, default_tenant_time_zone
				) VALUES (?, ?, ?)
				ON CONFLICT (settings_id) DO NOTHING
				""",
				InstallationSettingEntity.SINGLETON_ID,
				command.tenancyMode().name(),
				command.timeZone());
		if (inserted == 0) {
			return InitializationResult.ALREADY_INITIALIZED;
		}

		UserAccountEntity administrator = userAccountRepository.saveAndFlush(new UserAccountEntity(
				command.email(),
				passwordEncoder(command.passwordHashAlgorithm()).encode(command.password()),
				null,
				UserAccountEntity.AuthenticationSource.LOCAL));
		platformAdministratorRepository.save(
				new PlatformAdministratorEntity(administrator, null));

		if (command.tenancyMode() == JavaraProperties.TenancyMode.SINGLE) {
			createSingleTenant(command, administrator);
		}

		return InitializationResult.INITIALIZED;
	}

	private void createSingleTenant(BootstrapCommand command, UserAccountEntity administrator) {
		TenantEntity tenant = tenantRepository.saveAndFlush(new TenantEntity(
				UUID.randomUUID().toString(),
				command.applicationName(),
				TenantEntity.IdentityModel.GLOBAL,
				command.timeZone()));
		TenantMembershipEntity membership = tenantMembershipRepository.saveAndFlush(
				new TenantMembershipEntity(administrator, tenant));
		TenantRoleEntity tenantAdministratorRole = tenantRoleRepository.saveAndFlush(new TenantRoleEntity(
				tenant,
				"TENANT_ADMIN",
				"Tenant Administrator",
				"Default tenant administrator role created during installation."));
		membershipRoleAssignmentRepository.save(new MembershipRoleAssignmentEntity(
				membership,
				tenantAdministratorRole,
				administrator));
	}

	private static void validate(BootstrapCommand command) {
		if (command == null || !command.bootstrapAdminEnabled()) {
			throw new IllegalStateException(
					"First-run installation requires Bootstrap Admin credentials in the configuration.");
		}
		if (command.tenancyMode() == null || command.passwordHashAlgorithm() == null
				|| command.applicationName() == null || command.applicationName().isBlank()
				|| command.timeZone() == null || command.timeZone().isBlank()) {
			throw new IllegalStateException("First-run installation configuration is incomplete.");
		}
		if (command.email() == null || !command.email().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
				|| command.password() == null || command.password().length() < 12) {
			throw new IllegalStateException(
					"First-run Bootstrap Admin email and password are missing or invalid.");
		}
		if (command.passwordHashAlgorithm() == JavaraProperties.PasswordHashAlgorithm.BCRYPT
				&& command.password().getBytes(StandardCharsets.UTF_8).length > 72) {
			throw new IllegalStateException(
					"Bootstrap Admin password exceeds the 72-byte BCrypt limit; choose ARGON2.");
		}
	}

	private static PasswordEncoder passwordEncoder(JavaraProperties.PasswordHashAlgorithm algorithm) {
		return switch (algorithm) {
			case BCRYPT -> new BCryptPasswordEncoder();
			case ARGON2 -> Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
		};
	}

	public record BootstrapCommand(
			String applicationName,
			String timeZone,
			JavaraProperties.TenancyMode tenancyMode,
			JavaraProperties.PasswordHashAlgorithm passwordHashAlgorithm,
			boolean bootstrapAdminEnabled,
			String email,
			String password) {

		@Override
		public String toString() {
			return "BootstrapCommand[applicationName=" + applicationName + ", timeZone=" + timeZone
					+ ", tenancyMode=" + tenancyMode + ", passwordHashAlgorithm=" + passwordHashAlgorithm
					+ ", bootstrapAdminEnabled=" + bootstrapAdminEnabled + ", email=" + email
					+ ", password=[REDACTED]]";
		}
	}

	public enum InitializationResult {
		INITIALIZED,
		ALREADY_INITIALIZED
	}
}
