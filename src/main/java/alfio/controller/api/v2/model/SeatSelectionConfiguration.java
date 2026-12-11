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

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Set;

/**
 * The seat picker that the event page shows when the buyers choose their seats (SEAT_SELECTION_REQUIRED).
 * The picker is shown only when its address is valid: https, or http on the local machine for development.
 */
public class SeatSelectionConfiguration {

    // the browsers consider these hosts secure without https
    private static final Set<String> LOCAL_HOSTS = Set.of("localhost", "127.0.0.1", "[::1]");

    private final String pickerUrl;

    public SeatSelectionConfiguration(boolean required, String pickerUrl) {
        if (required && isValidPickerUrl(pickerUrl)) {
            this.pickerUrl = pickerUrl.trim();
        } else {
            this.pickerUrl = null;
        }
    }

    public boolean isEnabled() {
        return pickerUrl != null;
    }

    public String getPickerUrl() {
        return pickerUrl;
    }

    static boolean isValidPickerUrl(String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        try {
            var uri = new URI(url.trim());
            var scheme = uri.getScheme();
            var host = uri.getHost();
            if (scheme == null || host == null) {
                return false;
            }
            scheme = scheme.toLowerCase(Locale.ROOT);
            if (scheme.equals("https")) {
                return true;
            }
            return scheme.equals("http") && LOCAL_HOSTS.contains(host.toLowerCase(Locale.ROOT));
        } catch (URISyntaxException e) {
            return false;
        }
    }
}
