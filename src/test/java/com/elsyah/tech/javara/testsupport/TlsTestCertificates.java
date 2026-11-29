package com.elsyah.tech.javara.testsupport;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class TlsTestCertificates implements AutoCloseable {
    public static final String STORE_PASSWORD = "javara-test-only";

    private final Path directory;
    private final Path serverKeyStore;
    private final Path serverTrustStore;
    private final Path validClientKeyStore;
    private final Path expiredClientKeyStore;
    private final Path untrustedClientKeyStore;
    private final Path clientTrustStore;

    private TlsTestCertificates(Path directory) {
        this.directory = directory;
        serverKeyStore = directory.resolve("server.p12");
        serverTrustStore = directory.resolve("client-ca-trust.p12");
        validClientKeyStore = directory.resolve("client-valid.p12");
        expiredClientKeyStore = directory.resolve("client-expired.p12");
        untrustedClientKeyStore = directory.resolve("client-untrusted.p12");
        clientTrustStore = directory.resolve("server-trust.p12");
    }

    public static TlsTestCertificates create() {
        TlsTestCertificates certificates = null;
        try {
            certificates = new TlsTestCertificates(
                    Files.createTempDirectory("javara-tls-tests-"));
            certificates.generate();
            return certificates;
        } catch (IOException exception) {
            deleteAfterFailure(certificates, exception);
            throw new IllegalStateException("Could not create TLS test certificates", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            deleteAfterFailure(certificates, exception);
            throw new IllegalStateException("Could not create TLS test certificates", exception);
        }
    }

    public Path serverKeyStore() {
        return serverKeyStore;
    }

    public Path serverTrustStore() {
        return serverTrustStore;
    }

    public Path validClientKeyStore() {
        return validClientKeyStore;
    }

    public Path expiredClientKeyStore() {
        return expiredClientKeyStore;
    }

    public Path untrustedClientKeyStore() {
        return untrustedClientKeyStore;
    }

    public Path clientTrustStore() {
        return clientTrustStore;
    }

    private void generate() throws IOException, InterruptedException {
        Path caKeyStore = directory.resolve("client-ca.p12");
        Path caCertificate = directory.resolve("client-ca.crt");
        Path serverCertificate = directory.resolve("server.crt");

        runKeytool(
                "-genkeypair", "-alias", "server", "-keyalg", "RSA", "-keysize", "2048",
                "-validity", "365", "-dname", "CN=localhost",
                "-ext", "SAN=dns:localhost,ip:127.0.0.1",
                "-ext", "EKU=serverAuth",
                "-storetype", "PKCS12", "-keystore", serverKeyStore.toString(),
                "-storepass", STORE_PASSWORD, "-keypass", STORE_PASSWORD);
        runKeytool(
                "-exportcert", "-rfc", "-alias", "server",
                "-keystore", serverKeyStore.toString(), "-storetype", "PKCS12",
                "-storepass", STORE_PASSWORD, "-file", serverCertificate.toString());
        importCertificate("server", serverCertificate, clientTrustStore);

        runKeytool(
                "-genkeypair", "-alias", "client-ca", "-keyalg", "RSA", "-keysize", "2048",
                "-validity", "3650", "-dname", "CN=JAVARA Test Client CA",
                "-ext", "BC=ca:true", "-ext", "KU=keyCertSign,cRLSign",
                "-storetype", "PKCS12", "-keystore", caKeyStore.toString(),
                "-storepass", STORE_PASSWORD, "-keypass", STORE_PASSWORD);
        runKeytool(
                "-exportcert", "-rfc", "-alias", "client-ca",
                "-keystore", caKeyStore.toString(), "-storetype", "PKCS12",
                "-storepass", STORE_PASSWORD, "-file", caCertificate.toString());
        importCertificate("client-ca", caCertificate, serverTrustStore);

        generateClientCertificate(caKeyStore, caCertificate, validClientKeyStore, "valid", null);
        generateClientCertificate(
                caKeyStore, caCertificate, expiredClientKeyStore, "expired",
                "2020/01/01 00:00:00");
        runKeytool(
                "-genkeypair", "-alias", "untrusted", "-keyalg", "RSA", "-keysize", "2048",
                "-validity", "365", "-dname", "CN=Untrusted JAVARA Client",
                "-ext", "EKU=clientAuth",
                "-storetype", "PKCS12", "-keystore", untrustedClientKeyStore.toString(),
                "-storepass", STORE_PASSWORD, "-keypass", STORE_PASSWORD);
    }

    private void generateClientCertificate(
            Path caKeyStore,
            Path caCertificate,
            Path clientKeyStore,
            String alias,
            String startDate) throws IOException, InterruptedException {
        Path request = directory.resolve(alias + ".csr");
        Path certificate = directory.resolve(alias + ".crt");
        runKeytool(
                "-genkeypair", "-alias", alias, "-keyalg", "RSA", "-keysize", "2048",
                "-validity", "365", "-dname", "CN=JAVARA " + alias + " Client",
                "-storetype", "PKCS12", "-keystore", clientKeyStore.toString(),
                "-storepass", STORE_PASSWORD, "-keypass", STORE_PASSWORD);
        runKeytool(
                "-certreq", "-alias", alias, "-keystore", clientKeyStore.toString(),
                "-storetype", "PKCS12", "-storepass", STORE_PASSWORD,
                "-file", request.toString());
        List<String> signCommand = new ArrayList<>(List.of(
                "-gencert", "-alias", "client-ca",
                "-keystore", caKeyStore.toString(), "-storetype", "PKCS12",
                "-storepass", STORE_PASSWORD, "-infile", request.toString(),
                "-outfile", certificate.toString(), "-rfc", "-validity", "365",
                "-ext", "KU=digitalSignature", "-ext", "EKU=clientAuth"));
        if (startDate != null) {
            signCommand.add("-startdate");
            signCommand.add(startDate);
        }
        runKeytool(signCommand.toArray(String[]::new));
        importCertificate("client-ca", caCertificate, clientKeyStore);
        runKeytool(
                "-importcert", "-noprompt", "-alias", alias,
                "-keystore", clientKeyStore.toString(), "-storetype", "PKCS12",
                "-storepass", STORE_PASSWORD, "-file", certificate.toString());
    }

    private void importCertificate(String alias, Path certificate, Path keyStore)
            throws IOException, InterruptedException {
        runKeytool(
                "-importcert", "-noprompt", "-alias", alias,
                "-keystore", keyStore.toString(), "-storetype", "PKCS12",
                "-storepass", STORE_PASSWORD, "-file", certificate.toString());
    }

    private static void runKeytool(String... arguments) throws IOException, InterruptedException {
        Path executable = Path.of(
                System.getProperty("java.home"), "bin",
                System.getProperty("os.name").startsWith("Windows") ? "keytool.exe" : "keytool");
        List<String> command = new ArrayList<>();
        command.add(executable.toString());
        command.addAll(List.of(arguments));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int exitCode;
        try {
            exitCode = process.waitFor();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw exception;
        }
        if (exitCode != 0) {
            throw new IllegalStateException("keytool failed: " + output);
        }
    }

    private static void deleteAfterFailure(
            TlsTestCertificates certificates, Exception failure) {
        if (certificates != null) {
            try {
                certificates.close();
            } catch (IOException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
        }
    }

    @Override
    public void close() throws IOException {
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }
}
