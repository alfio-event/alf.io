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
package alfio.controller.api.v2.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class SeatSelectionConfigurationTest {

    @ParameterizedTest
    @ValueSource(strings = {
        "https://seats.example.org/picker",
        "HTTPS://seats.example.org/picker?event=1",
        "http://localhost:8081/picker",
        "http://127.0.0.1/picker",
        "http://[::1]:9000/picker"
    })
    void acceptsSecureAddresses(String url) {
        assertTrue(SeatSelectionConfiguration.isValidPickerUrl(url));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "   ",
        "http://seats.example.org/picker",
        "javascript:alert(1)",
        "data:text/html,<p>picker</p>",
        "//seats.example.org/picker",
        "seats.example.org/picker",
        "https://",
        "https://seats.example.org:99999/picker",
        "https://seats.example.org:0/picker",
        "https://user:secret@seats.example.org/picker"
    })
    void refusesOtherAddresses(String url) {
        assertFalse(SeatSelectionConfiguration.isValidPickerUrl(url));
    }

    @Test
    void pickerIsShownOnlyWhenSeatSelectionIsRequired() {
        var url = "https://seats.example.org/picker";
        var required = new SeatSelectionConfiguration(true, url);
        assertTrue(required.isEnabled());
        assertEquals(url, required.getPickerUrl());

        var notRequired = new SeatSelectionConfiguration(false, url);
        assertFalse(notRequired.isEnabled());
        assertNull(notRequired.getPickerUrl());
    }

    @Test
    void internationalizedHostIsConvertedToAscii() {
        var configuration = new SeatSelectionConfiguration(true, "https://bücher.example:8443/picker?event=1");
        assertTrue(configuration.isEnabled());
        assertEquals("https://xn--bcher-kva.example:8443/picker?event=1", configuration.getPickerUrl());
    }

    @Test
    void escapedCharactersAreKeptWhenTheHostIsConverted() {
        var configuration = new SeatSelectionConfiguration(true, "https://bücher.example/a%2Fb?name=x%26y#c%23d");
        assertEquals("https://xn--bcher-kva.example/a%2Fb?name=x%26y#c%23d", configuration.getPickerUrl());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "https://bücher.example:99999999999/picker",
        "https://bücher.example:0/picker",
        "https://user@bücher.example/picker"
    })
    void refusesInvalidAuthorityWithInternationalizedHost(String url) {
        assertFalse(SeatSelectionConfiguration.isValidPickerUrl(url));
    }

    @Test
    void pickerIsNotShownWithoutValidAddress() {
        assertFalse(new SeatSelectionConfiguration(true, null).isEnabled());
        assertFalse(new SeatSelectionConfiguration(true, "http://seats.example.org").isEnabled());
    }
}
