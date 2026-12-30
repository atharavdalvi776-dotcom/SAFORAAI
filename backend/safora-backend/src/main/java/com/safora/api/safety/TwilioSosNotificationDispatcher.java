package com.safora.api.safety;

import com.safora.api.config.ExternalApiProperties;
import com.safora.api.model.SosDeliveryStatus;
import com.safora.api.model.SosEvent;
import com.safora.api.model.TrustedContact;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Twilio Programmable Messaging SMS dispatcher for SOS alerts.
 * Remains inactive (returning RECORDED_PENDING_DISPATCH) until TWILIO_ENABLED=true
 * and valid credentials are supplied via environment variables.
 */
@Component
public class TwilioSosNotificationDispatcher implements SosNotificationDispatcher {

	private static final Logger log = LoggerFactory.getLogger(TwilioSosNotificationDispatcher.class);

	private final ExternalApiProperties properties;
	private final RestClient restClient;

	@Autowired
	public TwilioSosNotificationDispatcher(ExternalApiProperties properties) {
		this(createDefaultBuilder(), properties);
	}

	public TwilioSosNotificationDispatcher(RestClient.Builder builder, ExternalApiProperties properties) {
		this.properties = properties;
		this.restClient = builder.baseUrl(properties.twilio().baseUrl()).build();
	}

	private static RestClient.Builder createDefaultBuilder() {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(3000);
		factory.setReadTimeout(5000);
		return RestClient.builder().requestFactory(factory);
	}

	@Override
	public SosDeliveryStatus dispatch(SosEvent event, List<TrustedContact> contacts) {
		var twilio = properties.twilio();
		if (!twilio.enabled()
				|| isBlank(twilio.accountSid())
				|| isBlank(twilio.authToken())
				|| isBlank(twilio.fromNumber())
				|| contacts.isEmpty()) {
			return SosDeliveryStatus.RECORDED_PENDING_DISPATCH;
		}

		String authHeader = "Basic " + Base64.getEncoder().encodeToString(
				(twilio.accountSid() + ":" + twilio.authToken()).getBytes(StandardCharsets.UTF_8));
		String messageBody = String.format(
				Locale.ROOT,
				"SaforaAI SOS Alert: Location %.5f, %.5f.%s",
				event.getLatitude(),
				event.getLongitude(),
				event.getNote() == null ? "" : " Note: " + event.getNote());

		boolean allSucceeded = true;
		for (TrustedContact contact : contacts) {
			MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
			form.add("To", contact.getPhone());
			form.add("From", twilio.fromNumber());
			form.add("Body", messageBody);

			try {
				restClient.post()
						.uri("/2010-04-01/Accounts/{sid}/Messages.json", twilio.accountSid())
						.header(HttpHeaders.AUTHORIZATION, authHeader)
						.contentType(MediaType.APPLICATION_FORM_URLENCODED)
						.body(form)
						.retrieve()
						.toBodilessEntity();
			} catch (RestClientException ex) {
				log.error("twilio_sos_dispatch_failed sos_id={} contact_id={}", event.getId(), contact.getId());
				allSucceeded = false;
			}
		}

		return allSucceeded ? SosDeliveryStatus.DISPATCHED_TO_CONTACTS : SosDeliveryStatus.DELIVERY_FAILED;
	}

	private boolean isBlank(String s) {
		return s == null || s.isBlank();
	}
}
