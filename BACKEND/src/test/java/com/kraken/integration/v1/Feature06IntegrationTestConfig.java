package com.kraken.integration.v1;

import com.kraken.services.v1.AzureDevOpsAdapter;
import com.kraken.services.v1.JiraAdapter;
import com.kraken.services.v1.ProviderAdapterFactory;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.web.client.RestTemplate;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;

@TestConfiguration(proxyBeanMethods = false)
public class Feature06IntegrationTestConfig {

    @Bean("validationHttpClient")
    public RestTemplate validationHttpClient() throws Exception {
        return insecureRestTemplate();
    }

    @Bean("exportHttpClient")
    public RestTemplate exportHttpClient() throws Exception {
        return insecureRestTemplate();
    }

    @Bean
    @Primary
    public ProviderAdapterFactory providerAdapterFactory(JiraAdapter jiraAdapter,
                                                         AzureDevOpsAdapter azureDevOpsAdapter) {
        return new ProviderAdapterFactory(jiraAdapter, azureDevOpsAdapter);
    }

    private RestTemplate insecureRestTemplate() throws Exception {
        TrustManager[] trustAllManagers = new TrustManager[]{new X509TrustManager() {
            @Override
            public void checkClientTrusted(X509Certificate[] chain, String authType) {
            }

            @Override
            public void checkServerTrusted(X509Certificate[] chain, String authType) {
            }

            @Override
            public X509Certificate[] getAcceptedIssuers() {
                return new X509Certificate[0];
            }
        }};

        SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(null, trustAllManagers, new SecureRandom());
        HttpsURLConnection.setDefaultSSLSocketFactory(sslContext.getSocketFactory());

        HostnameVerifier trustAllHostnames = (hostname, session) -> true;
        HttpsURLConnection.setDefaultHostnameVerifier(trustAllHostnames);

        return new RestTemplate();
    }
}