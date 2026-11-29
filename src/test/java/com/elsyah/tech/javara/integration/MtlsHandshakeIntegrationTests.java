package com.elsyah.tech.javara.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.SecureRandom;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.web.server.Ssl;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;
import com.elsyah.tech.javara.testsupport.TlsTestCertificates;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "app.features.auth-api=false",
            "app.features.resource-server=false",
            "app.features.rate-limiting=false",
            "app.security.service-auth.enabled=false",
            "server.ssl.enabled=true",
            "server.ssl.client-auth=need",
            "server.ssl.key-store-type=PKCS12",
            "server.ssl.trust-store-type=PKCS12",
            "app.security.bootstrap-admin.enabled=false"
        })
class MtlsHandshakeIntegrationTests extends PostgresRedisTestSupport {
    private static final TlsTestCertificates CERTIFICATES = TlsTestCertificates.create();

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void configureTls(DynamicPropertyRegistry registry) {
        registry.add("server.ssl.key-store", () -> fileUri(CERTIFICATES.serverKeyStore()));
        registry.add("server.ssl.key-store-password", () -> TlsTestCertificates.STORE_PASSWORD);
        registry.add("server.ssl.trust-store", () -> fileUri(CERTIFICATES.serverTrustStore()));
        registry.add(
                "server.ssl.trust-store-password", () -> TlsTestCertificates.STORE_PASSWORD);
    }

    @AfterAll
    static void removeGeneratedCertificates() throws IOException {
        CERTIFICATES.close();
    }

    @Test
    void acceptsClientCertificateTrustedByConfiguredTrustStore() throws Exception {
        assertThat(requestStatus(CERTIFICATES.validClientKeyStore())).isEqualTo(200);
    }

    @Test
    void rejectsConnectionWithoutClientCertificate() {
        assertThatThrownBy(() -> requestStatus(null))
                .isInstanceOf(IOException.class);
    }

    @Test
    void rejectsClientCertificateNotSignedByConfiguredTrustStore() {
        assertThatThrownBy(() -> requestStatus(CERTIFICATES.untrustedClientKeyStore()))
                .isInstanceOf(IOException.class);
    }

    @Test
    void rejectsExpiredClientCertificate() {
        assertThatThrownBy(() -> requestStatus(CERTIFICATES.expiredClientKeyStore()))
                .isInstanceOf(IOException.class);
    }

    @Test
    void refusesToStartTlsServerWithIncorrectKeyStorePassword() {
        Ssl ssl = new Ssl();
        ssl.setEnabled(true);
        ssl.setKeyStore(fileUri(CERTIFICATES.serverKeyStore()));
        ssl.setKeyStoreType("PKCS12");
        ssl.setKeyStorePassword("incorrect-test-password");

        TomcatServletWebServerFactory factory = new TomcatServletWebServerFactory();
        factory.setPort(0);
        factory.setSsl(ssl);

        assertThatThrownBy(factory::getWebServer)
                .isInstanceOf(IllegalStateException.class)
                .hasStackTraceContaining("keystore password was incorrect");
    }

    private int requestStatus(Path clientKeyStore) throws Exception {
        SSLContext sslContext = SSLContext.getInstance("TLS");
        KeyManagerFactory keyManagerFactory = null;
        if (clientKeyStore != null) {
            KeyStore clientKeys = loadKeyStore(clientKeyStore);
            keyManagerFactory = KeyManagerFactory.getInstance(
                    KeyManagerFactory.getDefaultAlgorithm());
            keyManagerFactory.init(
                    clientKeys, TlsTestCertificates.STORE_PASSWORD.toCharArray());
        }

        KeyStore serverTrust = loadKeyStore(CERTIFICATES.clientTrustStore());
        TrustManagerFactory trustManagerFactory = TrustManagerFactory.getInstance(
                TrustManagerFactory.getDefaultAlgorithm());
        trustManagerFactory.init(serverTrust);
        sslContext.init(
                keyManagerFactory == null ? null : keyManagerFactory.getKeyManagers(),
                trustManagerFactory.getTrustManagers(),
                new SecureRandom());

        HttpsURLConnection connection = (HttpsURLConnection) URI.create(
                        "https://localhost:" + port + "/")
                .toURL()
                .openConnection();
        connection.setSSLSocketFactory(sslContext.getSocketFactory());
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);
        try {
            return connection.getResponseCode();
        } finally {
            connection.disconnect();
        }
    }

    private static KeyStore loadKeyStore(Path path) throws Exception {
        KeyStore keyStore = KeyStore.getInstance("PKCS12");
        try (InputStream input = Files.newInputStream(path)) {
            keyStore.load(input, TlsTestCertificates.STORE_PASSWORD.toCharArray());
        }
        return keyStore;
    }

    private static String fileUri(Path path) {
        return path.toUri().toString();
    }
}
