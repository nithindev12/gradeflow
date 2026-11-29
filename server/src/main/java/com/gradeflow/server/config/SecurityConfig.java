package com.gradeflow.server.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Every {@code /api/**} request except the health check must carry a valid Clerk
 * session token ({@code Authorization: Bearer <token>}). The token's subject
 * (the Clerk user id) decides whose data the request can see.
 *
 * <p>Tokens are verified with Clerk's public keys (JWKS), the issuer, the expiry
 * and the {@code azp} claim, which must be one of the allowed web app origins.</p>
 */
@Configuration
public class SecurityConfig {

    public static final String DEV_USER_ID = "dev-user";

    private static final Logger LOG = LoggerFactory.getLogger(SecurityConfig.class);

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, GradeflowProperties properties) throws Exception {
        http.csrf(csrf -> csrf.disable()) // stateless bearer tokens, no cookies
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/health", "/", "/error").permitAll()
                        .anyRequest().authenticated());

        if (properties.isDevAuth()) {
            if (properties.usesExternalDatabase()) {
                throw new IllegalStateException("AUTH_MODE=dev turns sign-in off and is only allowed with the local "
                        + "embedded database. Remove AUTH_MODE (or set it to clerk) when DATABASE_URL is set.");
            }
            LOG.warn("AUTH_MODE=dev: sign-in is DISABLED. Every request acts as '{}'. Local testing only.", DEV_USER_ID);
            http.addFilterBefore(new DevUserFilter(), AnonymousAuthenticationFilter.class);
        } else {
            http.oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.decoder(clerkJwtDecoder(properties))));
        }
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(GradeflowProperties properties) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(properties.normalizedOrigins());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setExposedHeaders(List.of("Content-Disposition"));
        cors.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }

    private static JwtDecoder clerkJwtDecoder(GradeflowProperties properties) {
        String issuer = properties.clerkIssuer() != null && !properties.clerkIssuer().isBlank()
                ? ClerkKeys.normalizeIssuer(properties.clerkIssuer())
                : ClerkKeys.issuerFromPublishableKey(properties.clerkPublishableKey());
        LOG.info("Verifying Clerk session tokens issued by {}", issuer);
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(issuer + "/.well-known/jwks.json").build();
        OAuth2TokenValidator<Jwt> validator = new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuer),
                new AuthorizedPartyValidator(properties.normalizedOrigins()));
        decoder.setJwtValidator(validator);
        return decoder;
    }

    /**
     * Clerk puts the origin of the page that requested the token in {@code azp}.
     * Rejecting unknown origins stops tokens issued to other sites from being used here.
     */
    static final class AuthorizedPartyValidator implements OAuth2TokenValidator<Jwt> {
        private final List<String> allowedOrigins;

        AuthorizedPartyValidator(List<String> allowedOrigins) {
            this.allowedOrigins = List.copyOf(allowedOrigins);
        }

        @Override
        public OAuth2TokenValidatorResult validate(Jwt token) {
            String azp = token.getClaimAsString("azp");
            if (azp == null || allowedOrigins.contains(azp)) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token",
                    "The token was issued for " + azp + ", which is not in ALLOWED_ORIGINS", null));
        }
    }

    /** Local testing only: signs every request in as one fixed user. */
    static final class DevUserFilter extends OncePerRequestFilter {
        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            SecurityContextHolder.getContext().setAuthentication(
                    UsernamePasswordAuthenticationToken.authenticated(DEV_USER_ID, null, List.of()));
            chain.doFilter(request, response);
        }
    }
}
