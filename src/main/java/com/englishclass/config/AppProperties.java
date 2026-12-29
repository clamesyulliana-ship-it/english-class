package com.englishclass.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private final Jwt jwt = new Jwt();
    private final Security security = new Security();
    private final Cors cors = new Cors();
    private final Cookie cookie = new Cookie();
    private final Mail mail = new Mail();
    private final Bootstrap bootstrap = new Bootstrap();
    private final DemoSeed demoSeed = new DemoSeed();
    private final Clock clock = new Clock();
    private final OpenApi openapi = new OpenApi();
    private int agendaMaxDays = 366;
    private Duration idempotencyTtl = Duration.ofDays(1);
    private int defaultNoticeHours = 24;

    public Jwt getJwt() { return jwt; }
    public Security getSecurity() { return security; }
    public Cors getCors() { return cors; }
    public Cookie getCookie() { return cookie; }
    public Mail getMail() { return mail; }
    public Bootstrap getBootstrap() { return bootstrap; }
    public DemoSeed getDemoSeed() { return demoSeed; }
    public Clock getClock() { return clock; }
    public OpenApi getOpenapi() { return openapi; }
    public int getAgendaMaxDays() { return agendaMaxDays; }
    public void setAgendaMaxDays(int agendaMaxDays) { this.agendaMaxDays = agendaMaxDays; }
    public Duration getIdempotencyTtl() { return idempotencyTtl; }
    public void setIdempotencyTtl(Duration idempotencyTtl) { this.idempotencyTtl = idempotencyTtl; }
    public int getDefaultNoticeHours() { return defaultNoticeHours; }
    public void setDefaultNoticeHours(int defaultNoticeHours) { this.defaultNoticeHours = defaultNoticeHours; }

    public static class Jwt {
        private String issuer;
        private String audience;
        private Duration accessTtl = Duration.ofMinutes(10);
        private Duration refreshTtl = Duration.ofDays(7);
        private String privateKeyLocation = "";
        private String publicKeyLocation = "";
        private String keyId = "english-class-1";

        public String getIssuer() { return issuer; }
        public void setIssuer(String issuer) { this.issuer = issuer; }
        public String getAudience() { return audience; }
        public void setAudience(String audience) { this.audience = audience; }
        public Duration getAccessTtl() { return accessTtl; }
        public void setAccessTtl(Duration accessTtl) { this.accessTtl = accessTtl; }
        public Duration getRefreshTtl() { return refreshTtl; }
        public void setRefreshTtl(Duration refreshTtl) { this.refreshTtl = refreshTtl; }
        public String getPrivateKeyLocation() { return privateKeyLocation; }
        public void setPrivateKeyLocation(String privateKeyLocation) { this.privateKeyLocation = privateKeyLocation; }
        public String getPublicKeyLocation() { return publicKeyLocation; }
        public void setPublicKeyLocation(String publicKeyLocation) { this.publicKeyLocation = publicKeyLocation; }
        public String getKeyId() { return keyId; }
        public void setKeyId(String keyId) { this.keyId = keyId; }
    }

    public static class Security {
        private int bcryptStrength = 12;
        private int passwordMinLength = 12;
        private Duration invitationTtl = Duration.ofDays(7);
        private Duration resetTtl = Duration.ofMinutes(30);
        private Duration confirmationTtl = Duration.ofHours(24);
        private int loginPerMinute = 10;
        private int refreshPerMinute = 30;
        private int forgotPerMinute = 5;
        private int invitationPerMinute = 10;
        private int registerPerMinute = 5;

        public int getBcryptStrength() { return bcryptStrength; }
        public void setBcryptStrength(int bcryptStrength) { this.bcryptStrength = bcryptStrength; }
        public int getPasswordMinLength() { return passwordMinLength; }
        public void setPasswordMinLength(int passwordMinLength) { this.passwordMinLength = passwordMinLength; }
        public Duration getInvitationTtl() { return invitationTtl; }
        public void setInvitationTtl(Duration invitationTtl) { this.invitationTtl = invitationTtl; }
        public Duration getResetTtl() { return resetTtl; }
        public void setResetTtl(Duration resetTtl) { this.resetTtl = resetTtl; }
        public Duration getConfirmationTtl() { return confirmationTtl; }
        public void setConfirmationTtl(Duration confirmationTtl) { this.confirmationTtl = confirmationTtl; }
        public int getLoginPerMinute() { return loginPerMinute; }
        public void setLoginPerMinute(int loginPerMinute) { this.loginPerMinute = loginPerMinute; }
        public int getRefreshPerMinute() { return refreshPerMinute; }
        public void setRefreshPerMinute(int refreshPerMinute) { this.refreshPerMinute = refreshPerMinute; }
        public int getForgotPerMinute() { return forgotPerMinute; }
        public void setForgotPerMinute(int forgotPerMinute) { this.forgotPerMinute = forgotPerMinute; }
        public int getInvitationPerMinute() { return invitationPerMinute; }
        public void setInvitationPerMinute(int invitationPerMinute) { this.invitationPerMinute = invitationPerMinute; }
        public int getRegisterPerMinute() { return registerPerMinute; }
        public void setRegisterPerMinute(int registerPerMinute) { this.registerPerMinute = registerPerMinute; }
    }

    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>(List.of("http://localhost:5173"));
        public List<String> getAllowedOrigins() { return allowedOrigins; }
        public void setAllowedOrigins(List<String> allowedOrigins) {
            this.allowedOrigins = allowedOrigins == null ? new ArrayList<>() : allowedOrigins.stream()
                    .flatMap(value -> java.util.Arrays.stream(value.split(",")))
                    .map(String::trim)
                    .filter(value -> !value.isBlank())
                    .toList();
        }
    }

    public static class Cookie {
        private String name = "ec_refresh";
        private boolean secure;
        private String sameSite = "Lax";
        private String path = "/api/v1/auth";
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public boolean isSecure() { return secure; }
        public void setSecure(boolean secure) { this.secure = secure; }
        public String getSameSite() { return sameSite; }
        public void setSameSite(String sameSite) { this.sameSite = sameSite; }
        public String getPath() { return path; }
        public void setPath(String path) { this.path = path; }
    }

    public static class Mail {
        private boolean exposeMailbox;
        private String mode = "local";
        private String host = "";
        private int port = 587;
        private String username = "";
        private String password = "";
        private String from = "";
        private boolean starttls = true;
        private boolean ssl;
        private String publicBaseUrl = "http://localhost:8080";
        private String brevoApiKey = "";

        public boolean isExposeMailbox() { return exposeMailbox; }
        public void setExposeMailbox(boolean exposeMailbox) { this.exposeMailbox = exposeMailbox; }
        public String getMode() { return mode; }
        public void setMode(String mode) { this.mode = mode; }
        public String getHost() { return host; }
        public void setHost(String host) { this.host = host; }
        public int getPort() { return port; }
        public void setPort(int port) { this.port = port; }
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public String getFrom() { return from; }
        public void setFrom(String from) { this.from = from; }
        public boolean isStarttls() { return starttls; }
        public void setStarttls(boolean starttls) { this.starttls = starttls; }
        public boolean isSsl() { return ssl; }
        public void setSsl(boolean ssl) { this.ssl = ssl; }
        public String getPublicBaseUrl() { return publicBaseUrl; }
        public void setPublicBaseUrl(String publicBaseUrl) { this.publicBaseUrl = publicBaseUrl; }
        public String getBrevoApiKey() { return brevoApiKey; }
        public void setBrevoApiKey(String brevoApiKey) { this.brevoApiKey = brevoApiKey; }
    }

    public static class Bootstrap {
        private boolean enabled;
        private String email = "";
        private String password = "";
        private String displayName = "";
        private String timezone = "";
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public String getDisplayName() { return displayName; }
        public void setDisplayName(String displayName) { this.displayName = displayName; }
        public String getTimezone() { return timezone; }
        public void setTimezone(String timezone) { this.timezone = timezone; }
    }

    public static class DemoSeed {
        private boolean enabled;
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
    }

    public static class Clock {
        private String mode = "system";
        public String getMode() { return mode; }
        public void setMode(String mode) { this.mode = mode; }
    }

    public static class OpenApi {
        private boolean enabled;
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
    }
}
