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
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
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
        if (blank(properties.getMail().getHost()) || blank(properties.getMail().getFrom())) {
            throw ApiExceptions.unavailable("MAIL_NOT_CONFIGURED",
                    "Falta el servidor de correo. Definí MAIL_HOST y MAIL_FROM para enviar la confirmación.");
        }
    }

    public void deliver(UserAccount user, String purpose, String rawToken) {
        if (!"smtp".equalsIgnoreCase(properties.getMail().getMode())) {
            return;
        }
        boolean confirmation = "EMAIL_CONFIRMATION".equals(purpose);
        if (blank(properties.getMail().getHost()) || blank(properties.getMail().getFrom())) {
            if (confirmation) {
                throw ApiExceptions.unavailable("MAIL_NOT_CONFIGURED",
                        "Falta el servidor de correo. Definí MAIL_HOST y MAIL_FROM para enviar la confirmación.");
            }
            log.warn("Correo {} no enviado: falta MAIL_HOST", purpose);
            return;
        }
        try {
            send(user.getNormalizedEmail(), user.getDisplayName(), purpose, rawToken);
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
