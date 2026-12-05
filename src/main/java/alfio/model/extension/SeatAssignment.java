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
package alfio.model.extension;

/**
 * A seat requested for a ticket, as sent to the {@code RESERVATION_SEATS_LOCK} extension event.
 *
 * @param ticketId the id of the reserved ticket
 * @param ticketCategoryId the category of the ticket
 * @param seatId the seat id chosen by the buyer, as defined by the external seating provider
 */
public record SeatAssignment(int ticketId, int ticketCategoryId, String seatId) {
}
