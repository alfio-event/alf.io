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
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * An access code which gives an additional option for free (see frontend/admin/src/event/promo-code):
 * the organizer creates and edits it, then an attendee opens the link of the code.
 */
class AccessCodeE2ETest extends BaseE2ETest {

    private static final String FREE_OPTION = "Parking";
    private static final String PAID_OPTION = "Lunch";

    @Override
    protected EnumSet<PaymentProxy> requiredPaymentProxies() {
        return EnumSet.of(PaymentProxy.OFFLINE);
    }

    @Override
    protected boolean withRestrictedCategory() {
        return true;
    }

    @Test
    void accessCodeGivesAnAdditionalOptionForFree() {
        var code = "VIP" + uniqueId().toUpperCase(Locale.ROOT);
        adminConsole.login();
        adminConsole.addAdditionalOption(slug, FREE_OPTION, 10);
        adminConsole.addAdditionalOption(slug, PAID_OPTION, 20);

        adminConsole.addAccessCode(slug, code, "Restricted", FREE_OPTION);
        assertEquals("Free: " + FREE_OPTION, adminConsole.accessCodeFreeOptions(slug, code));

        // changing something else must not remove the free option
        adminConsole.editAccessCodeDescription(slug, code, "Sponsors");
        assertEquals("Free: " + FREE_OPTION, adminConsole.accessCodeFreeOptions(slug, code));

        adminConsole.dropSession();
        assertDisplayed("10.00", reservationFlow.additionalOptionPrice(FREE_OPTION));
        assertEquals("Free", reservationFlow.additionalOptionPriceWithCode(FREE_OPTION, code));
        // the code applies only to the selected option
        assertDisplayed("20.00", reservationFlow.additionalOptionPriceWithCode(PAID_OPTION, code));
    }

    private static void assertDisplayed(String expectedAmount, String displayedPrice) {
        assertTrue(displayedPrice.contains(expectedAmount), () -> "expected " + expectedAmount + ", got: " + displayedPrice);
    }
}
