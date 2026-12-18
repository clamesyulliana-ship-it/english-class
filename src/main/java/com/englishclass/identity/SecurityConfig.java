package com.englishclass.identity;

import com.englishclass.config.AppProperties;
import com.englishclass.shared.error.ApiExceptions;
import com.englishclass.shared.security.Access;
import com.englishclass.shared.web.ProblemWriter;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtDecoder jwtDecoder, AppProperties properties,
                                           UserAccountRepository users, PermissionRepository permissions,
                                           UserRoleRepository userRoles, com.englishclass.teaching.TeacherRepository teachers,
                                           com.englishclass.students.StudentRepository students, ProblemWriter problems,
                                           OriginFilter originFilter, RateLimitFilter rateLimitFilter) throws Exception {
        CookieCsrfTokenRepository csrf = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrf.setCookiePath("/");
        CsrfTokenRequestAttributeHandler handler = new CsrfTokenRequestAttributeHandler();
        handler.setCsrfRequestAttributeName(null);
        http.csrf(csrfConfig -> csrfConfig.csrfTokenRepository(csrf).csrfTokenRequestHandler(handler)
                        .requireCsrfProtectionMatcher(request -> "POST".equals(request.getMethod())
                                && (request.getRequestURI().equals("/api/v1/auth/refresh")
                                || request.getRequestURI().equals("/api/v1/auth/logout"))))
                .cors(cors -> cors.configurationSource(cors(properties)))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers("/actuator/health", "/actuator/health/**").permitAll();
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout",
                            "/api/v1/auth/forgot-password", "/api/v1/auth/reset-password", "/api/v1/auth/accept-invitation",
                            "/api/v1/auth/register", "/api/v1/auth/confirm-email", "/api/v1/auth/resend-confirmation").permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/auth/confirm-email").permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/auth/csrf").permitAll();
                    if (properties.getOpenapi().isEnabled()) {
                        auth.requestMatchers(HttpMethod.GET, "/", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll();
                    }
                    auth.anyRequest().authenticated();
                })
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.decoder(jwtDecoder).jwtAuthenticationConverter(token -> {
                    UserAccount user = users.findById(UUID.fromString(token.getSubject())).orElse(null);
                    Number version = token.getClaim("securityVersion");
                    if (user == null || !"ACTIVE".equals(user.getStatus()) || version == null
                            || version.intValue() != user.getSecurityVersion()) {
                        throw new org.springframework.security.oauth2.core.OAuth2AuthenticationException(
                                new OAuth2Error("invalid_token", "La sesión ya no es válida.", null));
                    }
                    Access access = new Access(user.getId(), user.getNormalizedEmail(), user.getSecurityVersion(), user.getVersion(),
                            Set(userRoles.codesForUser(user.getId())), Set(permissions.codesForUser(user.getId())),
                            teachers.findByUserId(user.getId()).map(com.englishclass.teaching.TeacherProfile::getId).orElse(null),
                            students.findByUserId(user.getId()).map(com.englishclass.students.StudentProfile::getId).orElse(null));
                    JwtAuthenticationToken authentication = new JwtAuthenticationToken(token,
                            access.permissions().stream().map(SimpleGrantedAuthority::new).toList());
                    authentication.setDetails(access);
                    return authentication;
                })))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) -> problems.write(request, response, ApiExceptions.unauthenticated()))
                        .accessDeniedHandler((request, response, exception) -> problems.write(request, response, ApiExceptions.forbidden())))
                .addFilterBefore(rateLimitFilter, BearerTokenAuthenticationFilter.class)
                .addFilterBefore(originFilter, BearerTokenAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder(AppProperties properties) {
        return new BCryptPasswordEncoder(properties.getSecurity().getBcryptStrength());
    }

    @Bean
    JwtDecoder jwtDecoder(AppProperties properties) throws Exception {
        RSAPublicKey publicKey = publicKey(properties.getJwt().getPublicKeyLocation());
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(publicKey).build();
        OAuth2TokenValidator<Jwt> audience = new JwtClaimValidator<>("aud", value -> {
            if (value instanceof String string) {
                return properties.getJwt().getAudience().equals(string);
            }
            if (value instanceof Collection<?> collection) {
                return collection.contains(properties.getJwt().getAudience());
            }
            return false;
        });
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(properties.getJwt().getIssuer()), audience));
        return decoder;
    }

    @Bean
    JwtEncoder jwtEncoder(AppProperties properties) throws Exception {
        RSAPublicKey publicKey = publicKey(properties.getJwt().getPublicKeyLocation());
        RSAPrivateKey privateKey = privateKey(properties.getJwt().getPrivateKeyLocation());
        RSAKey jwk = new RSAKey.Builder(publicKey).privateKey(privateKey).keyID(properties.getJwt().getKeyId()).build();
        JWKSource<SecurityContext> source = new ImmutableJWKSet<>(new com.nimbusds.jose.jwk.JWKSet(jwk));
        return new NimbusJwtEncoder(source);
    }

    @Bean
    CorsConfigurationSource cors(AppProperties properties) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(properties.getCors().getAllowedOrigins());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    private static java.util.Set<String> Set(List<String> values) {
        return java.util.Set.copyOf(values);
    }

    static RSAPrivateKey privateKey(String location) throws Exception {
        return (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(
                new PKCS8EncodedKeySpec(pem(location, "PRIVATE KEY")));
    }

    static RSAPublicKey publicKey(String location) throws Exception {
        return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(
                new X509EncodedKeySpec(pem(location, "PUBLIC KEY")));
    }

    private static byte[] pem(String location, String type) throws IOException {
        if (location == null || location.isBlank()) {
            throw new IllegalStateException("Falta la ruta de la clave JWT. No se generan claves dentro del repositorio.");
        }
        String raw = location.contains("BEGIN")
                ? location.replace("\\n", "\n")
                : Files.readString(Path.of(location.trim()));
        String pem = raw
                .replace("-----BEGIN " + type + "-----", "")
                .replace("-----END " + type + "-----", "")
                .replaceAll("\\s", "");
        return Base64.getDecoder().decode(pem);
    }
}
