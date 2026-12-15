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
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.EnumSet;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The buyer chooses the seats in the seat picker of a seating provider, shown in a frame on the event page.
 * <p>
 * The test serves a fake seat picker from the machine that runs the tests: each button posts the seats
 * clicked so far to the event page. The browser must reach that machine, so the test runs only on a local
 * browser, not on BrowserStack.
 */
class SeatSelectionE2ETest extends BaseE2ETest {

    private static final String PICKER_PATH = "/seat-picker";

    // the ticket category of the seats comes from the address of the picker (?category=...)
    private static final String FAKE_PICKER = """
        <!doctype html>
        <html lang="en">
        <head><meta charset="utf-8"><title>Fake seat picker</title></head>
        <body>
        <button type="button" class="seat" id="seat-A-1">A-1</button>
        <button type="button" class="seat" id="seat-A-2">A-2</button>
        <script>
            var category = Number(new URLSearchParams(location.search).get('category'));
            var selected = [];
            document.querySelectorAll('button.seat').forEach(function (button) {
                button.addEventListener('click', function () {
                    selected.push({ ticketCategoryId: category, seatId: button.textContent });
                    window.parent.postMessage({ type: 'alfio.seat-selection', seats: selected }, '*');
                });
            });
        </script>
        </body>
        </html>
        """;

    // holds every seat of one event (the %s placeholder): stands in for the extension of the seating provider.
    // For any other event it returns null, so it holds no seats there
    private static final String SEATS_LOCK_SCRIPT = """
        function getScriptMetadata() {
            return {
                displayName: 'E2E seats lock',
                async: false,
                events: ['RESERVATION_SEATS_LOCK']
            };
        }

        function executeScript(scriptEvent) {
            if (String(event.getShortName()) !== '%s') {
                return null;
            }
            return { locked: true };
        }
        """;

    @RegisterExtension
    static final WireMockExtension PICKER = WireMockExtension.newInstance()
        .options(wireMockConfig().dynamicPort().bindAddress("127.0.0.1"))
        .build();

    @BeforeAll
    static void requireLocalBrowser() {
        Assumptions.assumeFalse(CI_RUN, "the browser on BrowserStack cannot reach the fake seat picker served by the test");
    }

    @Override
    protected EnumSet<PaymentProxy> requiredPaymentProxies() {
        // the event is not free of charge, so it needs at least one payment method
        return EnumSet.of(PaymentProxy.OFFLINE);
    }

    @Test
    void chosenSeatsAreSentWithTheReservation() {
        var categoryId = enableSeatSelection();

        reservationFlow.openEventPage();
        assertEquals("0", reservationFlow.quantityFromSeats(categoryId), "the quantity comes from the seat picker");

        // a message that does not come from the picker is ignored
        reservationFlow.postSeatSelectionFromPage(categoryId, "FORGED-1");
        assertEquals("", reservationFlow.selectedSeats(), "a message from another origin must be ignored");
        reservationFlow.chooseSeatsInPicker("A-1", "A-2");
        reservationFlow.waitForSelectedSeats("Selected seats: A-1, A-2");
        assertEquals("2", reservationFlow.quantityFromSeats(categoryId));

        // no extension holds the seats on this server: the reservation is refused, which proves that the
        // seats have been sent (without them, the error would be "Please select one seat for each ticket")
        var error = reservationFlow.continueAndWaitForError();
        assertTrue(error.contains("Some of the selected seats are no longer available"), () -> "unexpected error: " + error);
    }

    @Test
    void reservationKeepsTheChosenSeats() {
        var categoryId = enableSeatSelection();
        adminConsole.login();
        Assumptions.assumeTrue(adminConsole.isAdmin(), "managing extensions requires an administrator");
        var extension = "e2eseats" + uniqueId();
        try {
            adminConsole.createExtension(extension, SEATS_LOCK_SCRIPT.formatted(slug));
            adminConsole.logout();

            reservationFlow.openEventPage();
            reservationFlow.chooseSeatsInPicker("A-1");
            reservationFlow.waitForSelectedSeats("Selected seats: A-1");
            assertEquals("1", reservationFlow.quantityFromSeats(categoryId));
            reservationFlow.continueToReservation();
        } finally {
            // remove the extension, without hiding the original failure
            try {
                adminConsole.login();
                adminConsole.deleteExtensionIfPresent(extension);
            } catch (Exception _) {
                // ignore: the extension is unique to this run (its name contains the event slug)
            }
        }
    }

    /**
     * The organizer turns seat selection on for the event, with the address of the fake seat picker
     *
     * @return the id of the ticket category of the event
     */
    private int enableSeatSelection() {
        PICKER.stubFor(get(urlPathEqualTo(PICKER_PATH))
            .willReturn(ok(FAKE_PICKER).withHeader("Content-Type", "text/html; charset=utf-8")));

        reservationFlow.openEventPage();
        var categoryId = reservationFlow.firstCategoryId();
        var pickerUrl = "http://127.0.0.1:" + PICKER.getPort() + PICKER_PATH + "?category=" + categoryId;

        adminConsole.login();
        assertEquals(List.of("SEAT_SELECTION_REQUIRED", "SEAT_PICKER_URL"), adminConsole.eventSettingsInCard(slug, "seat-selection"),
            "the event settings should show the seat selection in its own card");
        // the form refuses seat selection without a picker address: save the address first
        adminConsole.saveEventSetting(slug, "SEAT_PICKER_URL", pickerUrl);
        adminConsole.saveEventYesNoSetting(slug, "SEAT_SELECTION_REQUIRED", "true");
        adminConsole.logout();
        return categoryId;
    }
}
