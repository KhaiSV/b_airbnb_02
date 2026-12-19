package com.example.airbnb_clone_02.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;

/**
 * Enables "Sign in with Google" only when GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET are configured
 * (in .env or as environment variables). Without them the app still runs and the Google button is hidden.
 * Redirect URI to register in Google Cloud: {baseUrl}/login/oauth2/code/google
 */
@Configuration
@ConditionalOnExpression("!'${GOOGLE_CLIENT_ID:}'.isBlank() && !'${GOOGLE_CLIENT_SECRET:}'.isBlank()")
public class GoogleOAuthConfig {

    @Bean
    public ClientRegistrationRepository clientRegistrationRepository(
            @Value("${GOOGLE_CLIENT_ID}") String clientId,
            @Value("${GOOGLE_CLIENT_SECRET}") String clientSecret) {
        ClientRegistration google = CommonOAuth2Provider.GOOGLE.getBuilder("google")
                .clientId(clientId.trim())
                .clientSecret(clientSecret.trim())
                .scope("openid", "profile", "email")
                .build();
        return new InMemoryClientRegistrationRepository(google);
    }
}
