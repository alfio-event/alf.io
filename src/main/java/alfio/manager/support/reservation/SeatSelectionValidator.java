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

import alfio.model.modification.TicketReservationWithOptionalCodeModification;
import alfio.util.ErrorsCode;
import org.apache.commons.lang3.StringUtils;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/**
 * Checks the seats requested in a reservation before the reservation is created.
 */
public final class SeatSelectionValidator {

    private SeatSelectionValidator() {
    }

    /**
     * Checks that every reservation line carries either no seats or exactly one seat for each ticket,
     * that no seat is requested twice, and that every line has seats if the event requires them.
     *
     * @param list the reservation lines
     * @param seatSelectionRequired whether the event requires a seat for every ticket; read only if a line has no seats
     * @throws InvalidSeatSelectionException if the seats do not match the tickets
     * @throws SeatSelectionRequiredException if seats are required and a line has none
     */
    public static void validate(List<TicketReservationWithOptionalCodeModification> list, BooleanSupplier seatSelectionRequired) {
        validateSeats(list);
        checkSeatsPresent(list, seatSelectionRequired);
    }

    /**
     * The error code of a seat selection that {@link #validate} would refuse, without throwing.
     */
    public static Optional<String> findError(List<TicketReservationWithOptionalCodeModification> list, BooleanSupplier seatSelectionRequired) {
        try {
            validate(list, seatSelectionRequired);
            return Optional.empty();
        } catch (InvalidSeatSelectionException _) {
            return Optional.of(ErrorsCode.STEP_1_INVALID_SEATS);
        } catch (SeatSelectionRequiredException _) {
            return Optional.of(ErrorsCode.STEP_1_SEATS_REQUIRED);
        }
    }

    private static void validateSeats(List<TicketReservationWithOptionalCodeModification> list) {
        var allSeats = new HashSet<String>();
        for (var ticketReservation : list) {
            var seats = ticketReservation.getSeats();
            if (seats.isEmpty()) {
                continue;
            }
            if (seats.size() != Objects.requireNonNullElse(ticketReservation.getQuantity(), 0)) {
                throw new InvalidSeatSelectionException("Expected one seat for each ticket in category " + ticketReservation.getTicketCategoryId());
            }
            for (var seat : seats) {
                if (StringUtils.isBlank(seat)) {
                    throw new InvalidSeatSelectionException("Blank seat id in category " + ticketReservation.getTicketCategoryId());
                }
                if (!allSeats.add(seat)) {
                    throw new InvalidSeatSelectionException("Seat " + seat + " requested twice");
                }
            }
        }
    }

    private static void checkSeatsPresent(List<TicketReservationWithOptionalCodeModification> list, BooleanSupplier seatSelectionRequired) {
        var categoriesWithoutSeats = list.stream()
            .filter(ticketReservation -> ticketReservation.getSeats().isEmpty())
            .map(TicketReservationWithOptionalCodeModification::getTicketCategoryId)
            .toList();
        if (!categoriesWithoutSeats.isEmpty() && seatSelectionRequired.getAsBoolean()) {
            throw new SeatSelectionRequiredException("Seats are required for categories " + categoriesWithoutSeats);
        }
    }
}
