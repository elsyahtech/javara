package com.elsyah.tech.javara.bootstrap.core;

import java.io.StringReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermission;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.NodeTuple;
import org.yaml.snakeyaml.nodes.ScalarNode;

@Component
public class BootstrapAdminConfigSanitizer {

	private static final Set<PosixFilePermission> OWNER_READ_WRITE =
			Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);

	private final Path modulesDirectory;

	public BootstrapAdminConfigSanitizer(
			@Value("${javara.config.modules-directory:./config/modules}") String modulesDirectory) {
		this.modulesDirectory = Path.of(modulesDirectory).toAbsolutePath().normalize();
	}

	public void removePersistedPassword() {
		Path securityConfig = modulesDirectory.resolve("security.yml");
		if (!Files.isRegularFile(securityConfig)) {
			return;
		}

		try {
			Path actualConfig = securityConfig.toRealPath();
			String original = Files.readString(actualConfig, StandardCharsets.UTF_8);
			SanitizedConfig sanitized = sanitize(original);
			if (sanitized.changed()) {
				writeAtomically(actualConfig, sanitized.content());
			}
		} catch (IOException exception) {
			throw new IllegalStateException(
					"Could not remove the Bootstrap Admin password from local security configuration.", exception);
		}
	}

	private static SanitizedConfig sanitize(String content) {
		Node root;
		try {
			root = new Yaml().compose(new StringReader(content));
		} catch (RuntimeException exception) {
			throw new IllegalStateException(
					"Could not parse local security configuration as YAML; no configuration was changed.");
		}
		MappingNode app = mappingValue(root, "app");
		MappingNode security = mappingValue(app, "security");
		MappingNode bootstrapAdmin = mappingValue(security, "bootstrap-admin");
		if (bootstrapAdmin == null) {
			return new SanitizedConfig(content, false);
		}

		Node password = mappingValueNode(bootstrapAdmin, "password");
		if (password == null) {
			return new SanitizedConfig(content, false);
		}
		if (bootstrapAdmin.getFlowStyle() == DumperOptions.FlowStyle.FLOW) {
			throw new IllegalStateException(
					"Flow-style Bootstrap Admin YAML cannot be sanitized safely; use block-style YAML.");
		}
		Node enabled = mappingValueNode(bootstrapAdmin, "enabled");

		List<TextEdit> edits = new ArrayList<>();
		if (enabled != null) {
			if (!(enabled instanceof ScalarNode scalarEnabled)) {
				throw new IllegalStateException(
						"Bootstrap Admin enabled setting must be a scalar value in local security configuration.");
			}
			edits.add(new TextEdit(
					scalarEnabled.getStartMark().getIndex(),
					scalarEnabled.getEndMark().getIndex(),
					"false"));
		}

		int passwordStart = lineStart(content, password.getStartMark().getIndex());
		int passwordEnd = lineEnd(content, password.getEndMark().getIndex());
		edits.add(new TextEdit(passwordStart, passwordEnd, ""));
		edits.sort((left, right) -> Integer.compare(right.start(), left.start()));

		StringBuilder sanitized = new StringBuilder(content);
		for (TextEdit edit : edits) {
			sanitized.replace(edit.start(), edit.end(), edit.replacement());
		}
		return new SanitizedConfig(sanitized.toString(), true);
	}

	private static MappingNode mappingValue(Node mapping, String key) {
		Node value = mappingValueNode(mapping, key);
		if (value == null) {
			return null;
		}
		if (!(value instanceof MappingNode result)) {
			throw new IllegalStateException(
					"Expected a YAML mapping for " + key + " in local security configuration.");
		}
		return result;
	}

	private static Node mappingValueNode(Node node, String key) {
		if (node == null) {
			return null;
		}
		if (!(node instanceof MappingNode mapping)) {
			throw new IllegalStateException(
					"Expected a YAML mapping while locating " + key + " in local security configuration.");
		}
		Node result = null;
		for (NodeTuple tuple : mapping.getValue()) {
			if (tuple.getKeyNode() instanceof ScalarNode scalarKey && key.equals(scalarKey.getValue())) {
				if (result != null) {
					throw new IllegalStateException(
							"Duplicate " + key + " keys found in local security configuration.");
				}
				result = tuple.getValueNode();
			}
		}
		return result;
	}

	private static int lineStart(String content, int index) {
		int lineFeed = content.lastIndexOf('\n', Math.max(0, index - 1));
		return lineFeed < 0 ? 0 : lineFeed + 1;
	}

	private static int lineEnd(String content, int index) {
		int lineFeed = content.indexOf('\n', index);
		return lineFeed < 0 ? content.length() : lineFeed + 1;
	}

	private static void writeAtomically(Path target, String content) throws IOException {
		Path temporaryFile = Files.createTempFile(target.getParent(), ".security-", ".yml");
		try {
			setOwnerOnlyPermissions(temporaryFile);
			Files.writeString(
					temporaryFile,
					content,
					StandardCharsets.UTF_8,
					StandardOpenOption.TRUNCATE_EXISTING);
			try {
				Files.move(
						temporaryFile,
						target,
						StandardCopyOption.ATOMIC_MOVE,
						StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException exception) {
				Files.move(temporaryFile, target, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(temporaryFile);
		}
	}

	private static void setOwnerOnlyPermissions(Path file) throws IOException {
		try {
			Files.setPosixFilePermissions(file, OWNER_READ_WRITE);
		} catch (UnsupportedOperationException exception) {
			java.io.File target = file.toFile();
			boolean readable = target.setReadable(false, false) && target.setReadable(true, true);
			boolean writable = target.setWritable(false, false) && target.setWritable(true, true);
			if (!readable || !writable) {
				throw new IOException("Could not restrict permissions for temporary security configuration.");
			}
		}
	}

	private record SanitizedConfig(String content, boolean changed) {
	}

	private record TextEdit(int start, int end, String replacement) {
	}
}
