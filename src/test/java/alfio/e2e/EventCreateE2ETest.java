/**
 * This file is part of alf.io.
 *
 * alf.io is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * alf.io is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with alf.io.  If not, see <http://www.gnu.org/licenses/>.
 */
package alfio.e2e;

import alfio.model.transaction.PaymentProxy;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;

class EventCreateE2ETest extends BaseE2ETest {

    @Override
    protected EnumSet<PaymentProxy> requiredPaymentProxies() {
        return EnumSet.of(PaymentProxy.OFFLINE);
    }

    @Test
    void preserveDraftAndShowRecommendedPrivacyLink() {
        adminConsole.login();
        adminConsole.verifyEventCreationDraft();
    }

    @Test
    void proposeEndValidateIntervalAndConvertTimeZone() {
        adminConsole.login();
        adminConsole.verifyEventIntervalBehavior();
    }

    /**
     * The other tests get their event from the API: this one goes through the whole form, with both kinds of
     * category. It checks that the event is saved as entered, that it can be published and sold, then deletes it
     * from its detail page.
     */
    @Test
    void createPublishAndDeleteEventFromTheForm() {
        var formSlug = "e2e-form-" + uniqueId();
        var event = eventDefinition(formSlug);
        var deleted = false;
        try {
            adminConsole.login();
            adminConsole.createEvent(event, true);
            adminConsole.verifySavedEvent(event, true);
            adminConsole.publishEvent(formSlug);
            adminConsole.logout();
            // an attendee can buy a ticket
            reservationFlowFor(formSlug).buyTicketWithBankTransfer("McForm");
            adminConsole.login();
            adminConsole.deleteEvent(formSlug);
            deleted = true;
        } finally {
            if (!deleted) {
                deleteEventIfExists(formSlug);
            }
        }
    }
}
