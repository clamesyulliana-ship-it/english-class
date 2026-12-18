package com.englishclass.shared.mail;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class LocalMailbox {

    private static final Logger log = LoggerFactory.getLogger(LocalMailbox.class);
    private final List<Message> messages = new ArrayList<>();

    public void store(UUID userId, String recipient, String purpose, String token, Instant createdAt) {
        synchronized (messages) {
            messages.add(new Message(userId, recipient, purpose, token, createdAt));
            if (messages.size() > 100) {
                messages.remove(0);
            }
        }
        log.info("Correo local guardado para el usuario {} con propósito {}", userId, purpose);
    }

    public List<Message> all() {
        synchronized (messages) {
            return List.copyOf(messages);
        }
    }

    public String latestToken(UUID userId, String purpose) {
        synchronized (messages) {
            for (int i = messages.size() - 1; i >= 0; i--) {
                Message message = messages.get(i);
                if (message.userId().equals(userId) && message.purpose().equals(purpose)) {
                    return message.token();
                }
            }
        }
        return null;
    }

    public record Message(UUID userId, String recipient, String purpose, String token, Instant createdAt) {
    }
}
