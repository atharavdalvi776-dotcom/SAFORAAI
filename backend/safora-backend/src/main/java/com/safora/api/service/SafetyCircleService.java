package com.safora.api.service;

import com.safora.api.dto.JourneyResponse;
import com.safora.api.dto.SosEventResponse;
import com.safora.api.dto.StartJourneyRequest;
import com.safora.api.dto.TriggerSosRequest;
import com.safora.api.dto.TrustedContactRequest;
import com.safora.api.dto.TrustedContactResponse;
import com.safora.api.dto.UpdateJourneyLocationRequest;
import com.safora.api.exception.ResourceNotFoundException;
import com.safora.api.model.Journey;
import com.safora.api.model.JourneyStatus;
import com.safora.api.model.SosDeliveryStatus;
import com.safora.api.model.SosEvent;
import com.safora.api.model.SosStatus;
import com.safora.api.model.TrustedContact;
import com.safora.api.model.User;
import com.safora.api.repository.JourneyRepository;
import com.safora.api.repository.SosEventRepository;
import com.safora.api.repository.TrustedContactRepository;
import com.safora.api.repository.UserRepository;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages trusted contacts, live journey sharing (with explicit consent),
 * and deliberate SOS emergency events.
 */
@Service
@Transactional(readOnly = true)
public class SafetyCircleService {

	private static final Logger log = LoggerFactory.getLogger(SafetyCircleService.class);
	private static final SecureRandom RANDOM = new SecureRandom();

	private final UserRepository userRepository;
	private final TrustedContactRepository trustedContactRepository;
	private final JourneyRepository journeyRepository;
	private final SosEventRepository sosEventRepository;
	private final com.safora.api.safety.SosNotificationDispatcher sosNotificationDispatcher;

	public SafetyCircleService(
			UserRepository userRepository,
			TrustedContactRepository trustedContactRepository,
			JourneyRepository journeyRepository,
			SosEventRepository sosEventRepository,
			com.safora.api.safety.SosNotificationDispatcher sosNotificationDispatcher) {
		this.userRepository = userRepository;
		this.trustedContactRepository = trustedContactRepository;
		this.journeyRepository = journeyRepository;
		this.sosEventRepository = sosEventRepository;
		this.sosNotificationDispatcher = sosNotificationDispatcher;
	}

	// --- Trusted Contacts ---

	public List<TrustedContactResponse> listContacts(Long userId) {
		return trustedContactRepository.findAllByUserIdOrderByIdAsc(userId)
				.stream()
				.map(this::toContactResponse)
				.toList();
	}

	@Transactional
	public TrustedContactResponse addContact(Long userId, TrustedContactRequest request) {
		User user = findUser(userId);
		TrustedContact contact = new TrustedContact(
				user,
				request.name().trim(),
				request.phone().trim(),
				request.email() == null ? null : request.email().trim(),
				request.relationship() == null ? null : request.relationship().trim());
		return toContactResponse(trustedContactRepository.save(contact));
	}

	@Transactional
	public void deleteContact(Long userId, Long contactId) {
		TrustedContact contact = trustedContactRepository.findByIdAndUserId(contactId, userId)
				.orElseThrow(() -> new ResourceNotFoundException("Trusted contact not found"));
		trustedContactRepository.delete(contact);
	}

	// --- Journey Sharing ---

	@Transactional
	public JourneyResponse startJourney(Long userId, StartJourneyRequest request) {
		User user = findUser(userId);
		journeyRepository.findFirstByUserIdAndStatusOrderByStartedAtDesc(userId, JourneyStatus.ACTIVE)
				.ifPresent(active -> {
					active.setStatus(JourneyStatus.COMPLETED);
					active.setEndedAt(Instant.now());
					journeyRepository.save(active);
				});

		Journey journey = new Journey(
				user,
				generateShareCode(),
				request.originLatitude(),
				request.originLongitude(),
				request.destinationLatitude(),
				request.destinationLongitude(),
				request.consentGiven());
		Journey saved = journeyRepository.save(journey);
		log.info("journey_started user_id={} journey_id={}", userId, saved.getId());
		return toJourneyResponse(saved);
	}

	@Transactional
	public JourneyResponse updateJourneyLocation(Long userId, Long journeyId, UpdateJourneyLocationRequest request) {
		Journey journey = journeyRepository.findByIdAndUserId(journeyId, userId)
				.orElseThrow(() -> new ResourceNotFoundException("Journey not found"));
		if (journey.getStatus() != JourneyStatus.ACTIVE) {
			throw new IllegalArgumentException("Cannot update location for a non-active journey");
		}
		journey.setCurrentLatitude(request.latitude());
		journey.setCurrentLongitude(request.longitude());
		journey.setLastLocationAt(Instant.now());
		return toJourneyResponse(journeyRepository.save(journey));
	}

	@Transactional
	public JourneyResponse completeJourney(Long userId, Long journeyId) {
		Journey journey = journeyRepository.findByIdAndUserId(journeyId, userId)
				.orElseThrow(() -> new ResourceNotFoundException("Journey not found"));
		journey.setStatus(JourneyStatus.COMPLETED);
		journey.setEndedAt(Instant.now());
		log.info("journey_completed user_id={} journey_id={}", userId, journeyId);
		return toJourneyResponse(journeyRepository.save(journey));
	}

	public JourneyResponse getActiveJourney(Long userId) {
		Journey journey = journeyRepository.findFirstByUserIdAndStatusOrderByStartedAtDesc(userId, JourneyStatus.ACTIVE)
				.orElseThrow(() -> new ResourceNotFoundException("No active journey found"));
		return toJourneyResponse(journey);
	}

	public JourneyResponse getSharedJourney(String shareCode) {
		Journey journey = journeyRepository.findByShareCode(shareCode)
				.orElseThrow(() -> new ResourceNotFoundException("Shared journey not found"));
		return toJourneyResponse(journey);
	}

	// --- SOS Events ---

	@Transactional
	public SosEventResponse triggerSos(Long userId, TriggerSosRequest request) {
		User user = findUser(userId);
		List<TrustedContact> contacts = trustedContactRepository.findAllByUserIdOrderByIdAsc(userId);

		// Prevent duplicate SOS creation/SMS dispatch within a 60-second window
		var recentActive = sosEventRepository
				.findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, SosStatus.ACTIVE)
				.filter(existing -> existing.getCreatedAt().isAfter(Instant.now().minusSeconds(60)));
		if (recentActive.isPresent()) {
			log.info("sos_deduplicated user_id={} sos_id={}", userId, recentActive.get().getId());
			return toSosResponse(recentActive.get(), contacts.size());
		}

		SosEvent event = new SosEvent(
				user,
				request.latitude(),
				request.longitude(),
				request.note() == null ? null : request.note().trim());
		SosEvent saved = sosEventRepository.save(event);
		SosDeliveryStatus deliveryStatus = sosNotificationDispatcher.dispatch(saved, contacts);
		saved.setDeliveryStatus(deliveryStatus);
		saved = sosEventRepository.save(saved);
		log.warn("sos_triggered user_id={} sos_id={} contacts={} delivery_status={}",
				userId, saved.getId(), contacts.size(), deliveryStatus);
		return toSosResponse(saved, contacts.size());
	}

	@Transactional
	public SosEventResponse resolveSos(Long userId, Long sosId) {
		SosEvent event = sosEventRepository.findByIdAndUserId(sosId, userId)
				.orElseThrow(() -> new ResourceNotFoundException("SOS event not found"));
		event.setStatus(SosStatus.RESOLVED);
		event.setResolvedAt(Instant.now());
		int contactCount = trustedContactRepository.findAllByUserIdOrderByIdAsc(userId).size();
		log.info("sos_resolved user_id={} sos_id={}", userId, sosId);
		return toSosResponse(sosEventRepository.save(event), contactCount);
	}

	public List<SosEventResponse> getSosHistory(Long userId) {
		int contactCount = trustedContactRepository.findAllByUserIdOrderByIdAsc(userId).size();
		return sosEventRepository.findAllByUserIdOrderByCreatedAtDesc(userId)
				.stream()
				.map(e -> toSosResponse(e, contactCount))
				.toList();
	}

	private User findUser(Long userId) {
		return userRepository.findById(userId)
				.orElseThrow(() -> new ResourceNotFoundException("User not found"));
	}

	private String generateShareCode() {
		byte[] bytes = new byte[8];
		RANDOM.nextBytes(bytes);
		return HexFormat.of().formatHex(bytes);
	}

	private TrustedContactResponse toContactResponse(TrustedContact c) {
		return new TrustedContactResponse(
				c.getId(), c.getName(), c.getPhone(), c.getEmail(), c.getRelationship(), c.getCreatedAt());
	}

	private JourneyResponse toJourneyResponse(Journey j) {
		return new JourneyResponse(
				j.getId(),
				j.getShareCode(),
				j.getStatus(),
				j.getOriginLatitude(),
				j.getOriginLongitude(),
				j.getDestinationLatitude(),
				j.getDestinationLongitude(),
				j.getCurrentLatitude(),
				j.getCurrentLongitude(),
				j.getLastLocationAt(),
				j.isConsentGiven(),
				j.getStartedAt(),
				j.getEndedAt());
	}

	private SosEventResponse toSosResponse(SosEvent e, int contactCount) {
		String notice = e.getDeliveryStatus() == SosDeliveryStatus.RECORDED_PENDING_DISPATCH
				? "SOS recorded on server. External SMS/push dispatch requires configuring a messaging provider."
				: "SOS event processed.";
		return new SosEventResponse(
				e.getId(),
				e.getLatitude(),
				e.getLongitude(),
				e.getNote(),
				e.getStatus(),
				e.getDeliveryStatus(),
				contactCount,
				notice,
				e.getCreatedAt(),
				e.getResolvedAt());
	}
}
