package com.safora.api.safety;

import com.safora.api.model.SosDeliveryStatus;
import com.safora.api.model.SosEvent;
import com.safora.api.model.TrustedContact;
import java.util.List;

/**
 * Dispatches SOS notifications to a user's trusted contacts via an external messaging provider.
 */
public interface SosNotificationDispatcher {

	SosDeliveryStatus dispatch(SosEvent event, List<TrustedContact> contacts);
}
