package ca.openosp.openo.integration.ebs.client.ng;

import org.apache.cxf.configuration.jsse.TLSClientParameters;
import org.apache.cxf.transport.http.HTTPConduit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLParameters;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link EdtClientBuilder#configureSsl(HTTPConduit)}.
 *
 * @since 2026-12-04
 */
@Tag("unit")
@Tag("mcedt")
@Tag("hcv")
@DisplayName("EdtClientBuilder configureSsl Unit Tests")
class EdtClientBuilderConfigureSslUnitTest {

    private HTTPConduit conduit;

    @BeforeEach
    void setUp() {
        conduit = mock(HTTPConduit.class);
    }

    @Test
    @DisplayName("should produce TLS parameters accepted by the Java HttpClient SSL engine")
    void shouldProduceTlsParametersAcceptedBySslEngine_whenConfiguringConduit() throws Exception {
        // Given
        when(conduit.getTlsClientParameters()).thenReturn(null);

        // When
        EdtClientBuilder.configureSsl(conduit);

        // Then
        TLSClientParameters tls = captureTlsParameters();
        String protocol = tls.getSecureSocketProtocol();
        // Mirror HttpClientHTTPConduit: an explicit protocol replaces the preferred defaults
        String[] protocols = protocol != null
                ? new String[]{protocol}
                : TLSClientParameters.getPreferredClientProtocols();
        SSLEngine engine = SSLContext.getDefault().createSSLEngine();
        SSLParameters params = new SSLParameters(null, protocols);

        assertThatCode(() -> engine.setSSLParameters(params)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("should leave the secure socket protocol unset so CXF negotiates TLS 1.2+")
    void shouldLeaveSecureSocketProtocolUnset_whenConfiguringConduit() {
        // Given
        when(conduit.getTlsClientParameters()).thenReturn(null);

        // When
        EdtClientBuilder.configureSsl(conduit);

        // Then
        assertThat(captureTlsParameters().getSecureSocketProtocol()).isNull();
    }

    @Test
    @DisplayName("should keep hostname verification and default trust managers")
    void shouldKeepHostnameVerificationAndDefaultTrust_whenConfiguringConduit() {
        // Given
        when(conduit.getTlsClientParameters()).thenReturn(null);

        // When
        EdtClientBuilder.configureSsl(conduit);

        // Then
        TLSClientParameters tls = captureTlsParameters();
        assertThat(tls.isDisableCNCheck()).isFalse();
        // Null trust managers make CXF fall back to the JVM default trust store
        assertThat(tls.getTrustManagers()).isNull();
    }

    @Test
    @DisplayName("should reuse TLS parameters already set on the conduit")
    void shouldReuseExistingParameters_whenConduitAlreadyHasTlsParameters() {
        // Given
        TLSClientParameters existing = new TLSClientParameters();
        when(conduit.getTlsClientParameters()).thenReturn(existing);

        // When
        EdtClientBuilder.configureSsl(conduit);

        // Then
        assertThat(captureTlsParameters()).isSameAs(existing);
    }

    @Test
    @DisplayName("should reject the TLS context name as a protocol")
    void shouldRejectTlsContextName_whenUsedAsSslEngineProtocol() throws Exception {
        // Given
        SSLEngine engine = SSLContext.getDefault().createSSLEngine();
        SSLParameters params = new SSLParameters(null, new String[]{"TLS"});

        // When / Then
        assertThatThrownBy(() -> engine.setSSLParameters(params))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported protocol: TLS");
    }

    private TLSClientParameters captureTlsParameters() {
        ArgumentCaptor<TLSClientParameters> captor = ArgumentCaptor.forClass(TLSClientParameters.class);
        verify(conduit).setTlsClientParameters(captor.capture());
        return captor.getValue();
    }
}
