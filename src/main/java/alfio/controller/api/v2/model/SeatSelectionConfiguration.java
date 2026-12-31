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

import java.net.IDN;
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
        this.pickerUrl = required ? normalizePickerUrl(pickerUrl) : null;
    }

    public boolean isEnabled() {
        return pickerUrl != null;
    }

    public String getPickerUrl() {
        return pickerUrl;
    }

    static boolean isValidPickerUrl(String url) {
        return normalizePickerUrl(url) != null;
    }

    /**
     * Returns the picker address with an internationalized host in its ASCII form,
     * or null if the event page cannot load the address in a frame.
     */
    static String normalizePickerUrl(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        try {
            var uri = asciiHost(new URI(url.trim()));
            var scheme = uri.getScheme();
            var host = uri.getHost();
            if (scheme == null || host == null || uri.getRawUserInfo() != null || uri.getPort() == 0 || uri.getPort() > 65535) {
                return null;
            }
            scheme = scheme.toLowerCase(Locale.ROOT);
            if (scheme.equals("https") || (scheme.equals("http") && LOCAL_HOSTS.contains(host.toLowerCase(Locale.ROOT)))) {
                return uri.toString();
            }
            return null;
        } catch (URISyntaxException | IllegalArgumentException _) {
            return null;
        }
    }

    // java.net.URI does not parse a host with non-ASCII characters: it keeps it in the authority instead
    private static URI asciiHost(URI uri) throws URISyntaxException {
        var authority = uri.getRawAuthority();
        if (uri.getHost() != null || authority == null || authority.contains("@") || authority.startsWith("[")) {
            return uri;
        }
        var portSeparator = authority.lastIndexOf(':');
        var host = portSeparator < 0 ? authority : authority.substring(0, portSeparator);
        var port = portSeparator < 0 ? "" : authority.substring(portSeparator);
        // replace only the host: the escaped characters of the path and of the query (%2F, %26) must stay escaped
        var address = new StringBuilder(uri.getScheme()).append("://").append(IDN.toASCII(host)).append(port).append(uri.getRawPath());
        if (uri.getRawQuery() != null) {
            address.append('?').append(uri.getRawQuery());
        }
        if (uri.getRawFragment() != null) {
            address.append('#').append(uri.getRawFragment());
        }
        return new URI(address.toString());
    }
}
