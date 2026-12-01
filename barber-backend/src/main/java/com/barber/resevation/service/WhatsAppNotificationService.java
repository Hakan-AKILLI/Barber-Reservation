package com.barber.resevation.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

@Slf4j
@Service
public class WhatsAppNotificationService {

    @Value("${twilio.account.sid:}")
    private String accountSid;

    @Value("${twilio.auth.token:}")
    private String authToken;

    @Value("${twilio.whatsapp.from:}")
    private String fromNumber;

    @Value("${twilio.content.sid:}")
    private String contentSid;

    private final RestTemplate restTemplate = new RestTemplate();

    @Async
    public void sendAppointmentConfirmation(String toPhoneNumber) {
        sendTemplateMessage(toPhoneNumber, "Onay");
    }

    @Async
    public void sendAppointmentCancellation(String toPhoneNumber) {
        sendTemplateMessage(toPhoneNumber, "İptal");
    }

    @Async
    public void sendReminderMessage(String toPhoneNumber, String messageBody) {
        if (!isConfigured()) {
            log.info("Twilio yapılandırılmadığı için hatırlatma mesajı atlandı -> {}: {}", toPhoneNumber, messageBody);
            return;
        }

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("From", fromNumber);
        body.add("To", "whatsapp:" + formatPhoneNumber(toPhoneNumber));
        body.add("Body", messageBody);

        postToTwilio(body, "Hatırlatma");
    }

    private void sendTemplateMessage(String toPhoneNumber, String label) {
        if (!isConfigured()) {
            log.info("Twilio yapılandırılmadığı için {} WhatsApp mesajı atlandı -> {}", label, toPhoneNumber);
            return;
        }

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("From", fromNumber);
        body.add("To", "whatsapp:" + formatPhoneNumber(toPhoneNumber));
        body.add("ContentSid", contentSid);

        postToTwilio(body, label);
    }

    private void postToTwilio(MultiValueMap<String, String> body, String label) {
        String url = "https://api.twilio.com/2010-04-01/Accounts/" + accountSid + "/Messages.json";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.setBasicAuth(accountSid, authToken);

        try {
            String response = restTemplate.postForObject(url, new HttpEntity<>(body, headers), String.class);
            log.info("{} WhatsApp mesajı gönderildi: {}", label, response);
        } catch (Exception e) {
            log.error("{} WhatsApp mesajı gönderilirken hata oluştu: {}", label, e.getMessage());
        }
    }

    private boolean isConfigured() {
        return accountSid != null && !accountSid.isBlank()
                && authToken != null && !authToken.isBlank()
                && fromNumber != null && !fromNumber.isBlank();
    }

    private String formatPhoneNumber(String toPhoneNumber) {
        String formatted = toPhoneNumber.trim()
                .replaceAll("\\s+", "");
        if (formatted.startsWith("0")) {
            return "+90" + formatted.substring(1);
        }
        if (!formatted.startsWith("+")) {
            return formatted.startsWith("90") ? "+" + formatted : "+90" + formatted;
        }
        return formatted;
    }
}