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
package alfio.manager.support.reservation;

import java.util.List;
import java.util.Objects;

/**
 * Thrown when the requested seats cannot be held for a reservation,
 * either because the seating provider rejected them or because no provider handled the request.
 */
public class SeatsNotAvailableException extends RuntimeException {

    private final List<String> unavailableSeats;

    public SeatsNotAvailableException(List<String> unavailableSeats) {
        super("Seats not available: " + unavailableSeats);
        this.unavailableSeats = unavailableSeats == null ? List.of() : unavailableSeats.stream().filter(Objects::nonNull).toList();
    }

    public List<String> getUnavailableSeats() {
        return unavailableSeats;
    }
}
