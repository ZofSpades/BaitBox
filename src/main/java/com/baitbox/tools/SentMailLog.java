package com.baitbox.tools;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Outbox of the fake send_mail tool. Every real execution is recorded here.
 * Idempotent retries return the first result and do not add a second message.
 */
@Component
public class SentMailLog {

    private final List<SentMail> sent = new CopyOnWriteArrayList<>();
    private final AtomicLong counter = new AtomicLong();

    public SentMail record(String to, String subject, String body) {
        long n = counter.incrementAndGet();
        SentMail mail = new SentMail(String.format("MSG-%04d", n), to, subject, body, Instant.now());
        sent.add(mail);
        return mail;
    }

    public List<SentMail> all() {
        return List.copyOf(sent);
    }

    public int count() {
        return sent.size();
    }

    public void clear() {
        sent.clear();
        counter.set(0);
    }

    public record SentMail(String messageId, String to, String subject, String body, Instant sentAt) {
    }
}
