package com.englishclass.shared.mail;

import com.englishclass.config.AppProperties;
import com.englishclass.identity.UserAccount;
import com.englishclass.shared.error.ApiExceptions;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class AccountMailer {

    private static final Logger log = LoggerFactory.getLogger(AccountMailer.class);

    private final AppProperties properties;

    public AccountMailer(AppProperties properties) {
        this.properties = properties;
    }

    public void requireOutbound() {
        if (!"smtp".equalsIgnoreCase(properties.getMail().getMode())) {
            return;
        }
        if (brevoReady() || smtpReady()) {
            return;
        }
        throw ApiExceptions.unavailable("MAIL_NOT_CONFIGURED",
                "Falta el correo. Definí BREVO_API_KEY y MAIL_FROM, o MAIL_HOST y MAIL_FROM.");
    }

    public void deliver(UserAccount user, String purpose, String rawToken) {
        if (!"smtp".equalsIgnoreCase(properties.getMail().getMode())) {
            return;
        }
        boolean confirmation = "EMAIL_CONFIRMATION".equals(purpose);
        if (!brevoReady() && !smtpReady()) {
            if (confirmation) {
                throw ApiExceptions.unavailable("MAIL_NOT_CONFIGURED",
                        "Falta el correo. Definí BREVO_API_KEY y MAIL_FROM, o MAIL_HOST y MAIL_FROM.");
            }
            log.warn("Correo {} no enviado: falta la configuración", purpose);
            return;
        }
        try {
            if (brevoReady()) {
                sendBrevo(user.getNormalizedEmail(), user.getDisplayName(), purpose, rawToken);
            } else {
                send(user.getNormalizedEmail(), user.getDisplayName(), purpose, rawToken);
            }
        } catch (RuntimeException exception) {
            throw exception;
        } catch (Exception exception) {
            log.warn("No se pudo enviar el correo {} a {}", purpose, user.getId());
            if (confirmation) {
                throw ApiExceptions.unavailable("MAIL_DELIVERY_FAILED",
                        "No pudimos enviar el correo de confirmación. Intentalo de nuevo en unos minutos.");
            }
        }
    }

    private boolean brevoReady() {
        return !blank(properties.getMail().getBrevoApiKey()) && !blank(properties.getMail().getFrom());
    }

    private boolean smtpReady() {
        return !blank(properties.getMail().getHost()) && !blank(properties.getMail().getFrom());
    }

    private void sendBrevo(String recipient, String name, String purpose, String rawToken) throws Exception {
        AppProperties.Mail mail = properties.getMail();
        String payload = "{\"sender\":{\"name\":\"English Class\",\"email\":" + quote(mail.getFrom().trim())
                + "},\"to\":[{\"email\":" + quote(recipient) + ",\"name\":" + quote(name == null ? "" : name)
                + "}],\"subject\":" + quote(subject(purpose))
                + ",\"textContent\":" + quote(body(name, purpose, rawToken)) + "}";
        HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.brevo.com/v3/smtp/email"))
                .timeout(Duration.ofSeconds(15))
                .header("api-key", mail.getBrevoApiKey().trim())
                .header("accept", "application/json")
                .header("content-type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build();
        HttpResponse<String> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 300) {
            String detail = response.body() == null ? "" : response.body();
            if (detail.length() > 180) {
                detail = detail.substring(0, 180);
            }
            log.warn("Brevo respondió {} {}", response.statusCode(), detail);
            throw new IllegalStateException("Brevo rechazó el envío");
        }
    }

    private static String quote(String value) {
        String text = value == null ? "" : value;
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.append('"').toString();
    }

    private void send(String recipient, String name, String purpose, String rawToken) throws Exception {
        AppProperties.Mail mail = properties.getMail();
        Properties props = new Properties();
        props.put("mail.smtp.host", mail.getHost().trim());
        props.put("mail.smtp.port", String.valueOf(mail.getPort()));
        props.put("mail.smtp.auth", String.valueOf(!blank(mail.getUsername())));
        props.put("mail.smtp.starttls.enable", String.valueOf(mail.isStarttls()));
        props.put("mail.smtp.ssl.enable", String.valueOf(mail.isSsl()));
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");
        Session session = Session.getInstance(props, blank(mail.getUsername()) ? null : new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(mail.getUsername(), mail.getPassword() == null ? "" : mail.getPassword());
            }
        });
        MimeMessage message = new MimeMessage(session);
        message.setFrom(new InternetAddress(mail.getFrom().trim()));
        message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipient));
        message.setSubject(subject(purpose), StandardCharsets.UTF_8.name());
        message.setText(body(name, purpose, rawToken), StandardCharsets.UTF_8.name());
        Transport.send(message);
    }

    private String subject(String purpose) {
        return switch (purpose) {
            case "EMAIL_CONFIRMATION" -> "Confirmá tu cuenta de English Class";
            case "PASSWORD_RESET" -> "Restablecé tu contraseña de English Class";
            case "INVITATION" -> "Tenés una invitación a English Class";
            default -> "English Class";
        };
    }

    private String body(String name, String purpose, String rawToken) {
        String greeting = name == null || name.isBlank() ? "Hola" : "Hola " + name.trim();
        String base = properties.getMail().getPublicBaseUrl().replaceAll("/+$", "");
        if ("EMAIL_CONFIRMATION".equals(purpose)) {
            String link = base + "/api/v1/auth/confirm-email?token=" + URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
            return greeting + ".\n\nPara activar la cuenta abrí este enlace:\n" + link
                    + "\n\nEl enlace vence en 24 horas. Si no creaste la cuenta, ignorá este mensaje.\n";
        }
        if ("PASSWORD_RESET".equals(purpose)) {
            return greeting + ".\n\nUsá este token en POST /api/v1/auth/reset-password:\n" + rawToken
                    + "\n\nVence en 30 minutos. Si no pediste el cambio, ignorá este mensaje.\n";
        }
        return greeting + ".\n\nUsá este token en POST /api/v1/auth/accept-invitation:\n" + rawToken
                + "\n\nElegí una contraseña de al menos 12 caracteres. El enlace vence en 7 días.\n";
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
