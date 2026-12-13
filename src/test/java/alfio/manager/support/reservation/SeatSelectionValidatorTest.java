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

import alfio.model.modification.TicketReservationModification;
import alfio.model.modification.TicketReservationWithOptionalCodeModification;
import alfio.util.ErrorsCode;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SeatSelectionValidatorTest {

    private static TicketReservationWithOptionalCodeModification line(int categoryId, int quantity, List<String> seats) {
        var modification = new TicketReservationModification();
        modification.setTicketCategoryId(categoryId);
        modification.setQuantity(quantity);
        modification.setSeats(seats);
        return new TicketReservationWithOptionalCodeModification(modification, Optional.empty());
    }

    @Test
    void acceptsLinesWithoutSeats() {
        assertDoesNotThrow(() -> SeatSelectionValidator.validate(List.of(line(1, 2, null), line(2, 1, List.of())), () -> false));
    }

    @Test
    void acceptsOneDistinctSeatPerTicket() {
        assertDoesNotThrow(() -> SeatSelectionValidator.validate(List.of(line(1, 2, List.of("A-1", "A-2")), line(2, 1, List.of("B-1"))), () -> false));
    }

    @Test
    void rejectsWrongSeatCount() {
        assertThrows(InvalidSeatSelectionException.class, () -> SeatSelectionValidator.validate(List.of(line(1, 2, List.of("A-1"))), () -> false));
    }

    @Test
    void rejectsBlankSeat() {
        assertThrows(InvalidSeatSelectionException.class, () -> SeatSelectionValidator.validate(List.of(line(1, 1, List.of(" "))), () -> false));
    }

    @Test
    void rejectsTheSameSeatAcrossLines() {
        assertThrows(InvalidSeatSelectionException.class, () -> SeatSelectionValidator.validate(List.of(line(1, 1, List.of("A-1")), line(2, 1, List.of("A-1"))), () -> false));
    }

    @Test
    void rejectsLinesWithoutSeatsWhenSeatsAreRequired() {
        assertThrows(SeatSelectionRequiredException.class, () -> SeatSelectionValidator.validate(List.of(line(1, 1, List.of("A-1")), line(2, 1, List.of())), () -> true));
    }

    @Test
    void readsTheRequirementOnlyForLinesWithoutSeats() {
        assertDoesNotThrow(() -> SeatSelectionValidator.validate(List.of(line(1, 1, List.of("A-1"))), () -> {
            throw new AssertionError("the requirement must not be read");
        }));
    }

    @Test
    void reportsTheErrorCodeWithoutThrowing() {
        assertEquals(Optional.of(ErrorsCode.STEP_1_INVALID_SEATS), SeatSelectionValidator.findError(List.of(line(1, 2, List.of("A-1"))), () -> false));
        assertEquals(Optional.of(ErrorsCode.STEP_1_SEATS_REQUIRED), SeatSelectionValidator.findError(List.of(line(1, 1, List.of())), () -> true));
        assertEquals(Optional.empty(), SeatSelectionValidator.findError(List.of(line(1, 1, List.of("A-1"))), () -> true));
    }

    @Test
    void nullEntriesFromTheProviderAreIgnored() {
        var exception = new SeatsNotAvailableException(Arrays.asList("A-1", null));
        assertEquals(List.of("A-1"), exception.getUnavailableSeats());
    }
}
