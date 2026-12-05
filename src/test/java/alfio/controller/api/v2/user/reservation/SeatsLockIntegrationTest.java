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
package alfio.controller.api.v2.user.reservation;

import alfio.TestConfiguration;
import alfio.config.DataSourceConfiguration;
import alfio.config.Initializer;
import alfio.controller.api.ControllerConfiguration;
import alfio.extension.ExtensionService;
import alfio.manager.EventManager;
import alfio.manager.TicketReservationManager;
import alfio.manager.support.reservation.InvalidSeatSelectionException;
import alfio.manager.support.reservation.SeatsNotAvailableException;
import alfio.manager.user.UserManager;
import alfio.model.Event;
import alfio.model.PriceContainer;
import alfio.model.TicketCategory;
import alfio.model.metadata.AlfioMetadata;
import alfio.model.modification.DateTimeModification;
import alfio.model.modification.TicketCategoryModification;
import alfio.model.modification.TicketReservationModification;
import alfio.model.modification.TicketReservationWithOptionalCodeModification;
import alfio.repository.EventRepository;
import alfio.repository.TicketRepository;
import alfio.repository.TicketCategoryRepository;
import alfio.repository.system.ConfigurationRepository;
import alfio.repository.user.OrganizationRepository;
import alfio.test.util.AlfioIntegrationTest;
import alfio.test.util.IntegrationTestUtil;
import alfio.util.ClockProvider;
import org.apache.commons.lang3.time.DateUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Stream;

import static alfio.controller.api.v2.user.reservation.BaseReservationFlowTest.insertExtension;
import static alfio.test.util.IntegrationTestUtil.*;
import static org.junit.jupiter.api.Assertions.*;

@AlfioIntegrationTest
@ContextConfiguration(classes = {DataSourceConfiguration.class, TestConfiguration.class, ControllerConfiguration.class})
@ActiveProfiles({Initializer.PROFILE_DEV, Initializer.PROFILE_DISABLE_JOBS, Initializer.PROFILE_INTEGRATION_TEST})
class SeatsLockIntegrationTest {

    private final OrganizationRepository organizationRepository;
    private final UserManager userManager;
    private final ExtensionService extensionService;
    private final ClockProvider clockProvider;
    private final EventManager eventManager;
    private final EventRepository eventRepository;
    private final ConfigurationRepository configurationRepository;
    private final TicketReservationManager ticketReservationManager;
    private final TicketCategoryRepository ticketCategoryRepository;
    private final TicketRepository ticketRepository;

    @Autowired
    SeatsLockIntegrationTest(OrganizationRepository organizationRepository,
                             EventManager eventManager,
                             EventRepository eventRepository,
                             UserManager userManager,
                             ClockProvider clockProvider,
                             ConfigurationRepository configurationRepository,
                             TicketCategoryRepository ticketCategoryRepository,
                             TicketRepository ticketRepository,
                             TicketReservationManager ticketReservationManager,
                             ExtensionService extensionService) {
        this.organizationRepository = organizationRepository;
        this.userManager = userManager;
        this.extensionService = extensionService;
        this.clockProvider = clockProvider;
        this.eventManager = eventManager;
        this.eventRepository = eventRepository;
        this.configurationRepository = configurationRepository;
        this.ticketReservationManager = ticketReservationManager;
        this.ticketCategoryRepository = ticketCategoryRepository;
        this.ticketRepository = ticketRepository;
    }

    private Event createEvent() {
        try {
            IntegrationTestUtil.ensureMinimalConfiguration(configurationRepository);
            insertExtension(extensionService, "/seats-lock-extension.js", false, true, "SeatsLock", Stream.of("'RESERVATION_SEATS_LOCK'"));
            var clock = clockProvider.getClock();
            List<TicketCategoryModification> categories = List.of(
                new TicketCategoryModification(null, "default", TicketCategory.TicketAccessType.INHERIT, AVAILABLE_SEATS,
                    new DateTimeModification(LocalDate.now(clock).minusDays(1), LocalTime.now(clock)),
                    new DateTimeModification(LocalDate.now(clock).plusDays(1), LocalTime.now(clock)),
                    DESCRIPTION, new BigDecimal("10.00"), false, "", false, null, null, null, null, null, 0, null, null, AlfioMetadata.empty())
            );
            return initEvent(categories, organizationRepository, userManager, eventManager, eventRepository, List.of(), Event.EventFormat.IN_PERSON, PriceContainer.VatStatus.INCLUDED).getLeft();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private String reserve(Event event, int quantity, List<String> seats) {
        var categoryId = ticketCategoryRepository.findAllTicketCategories(event.getId()).getFirst().getId();
        var ticketRequest = new TicketReservationModification();
        ticketRequest.setQuantity(quantity);
        ticketRequest.setTicketCategoryId(categoryId);
        ticketRequest.setSeats(seats);
        var request = List.of(new TicketReservationWithOptionalCodeModification(ticketRequest, Optional.empty()));
        return ticketReservationManager.createTicketReservation(event, request, List.of(), DateUtils.addDays(new Date(), 1), Optional.empty(), Locale.ENGLISH, false, null);
    }

    private List<String> seatsInReservation(String reservationId) {
        return ticketRepository.findTicketsInReservation(reservationId).stream()
            .sorted(Comparator.comparing(alfio.model.Ticket::getId))
            .map(ticket -> ticketRepository.getTicketMetadata(ticket.getId()).getSeatId().orElse(null))
            .toList();
    }

    @Test
    void acceptedSeatsAreStoredOnTickets() {
        var event = createEvent();
        var reservationId = reserve(event, 2, List.of("A-1", "A-2"));
        assertEquals(List.of("A-1", "A-2"), seatsInReservation(reservationId));
    }

    @Test
    void rejectedSeatRefusesTheReservation() {
        var event = createEvent();
        var exception = assertThrows(SeatsNotAvailableException.class, () -> reserve(event, 2, List.of("A-1", "TAKEN-2")));
        assertEquals(List.of("TAKEN-2"), exception.getUnavailableSeats());
    }

    @Test
    void failingScriptRefusesTheReservation() {
        var event = createEvent();
        var exception = assertThrows(SeatsNotAvailableException.class, () -> reserve(event, 1, List.of("FAIL")));
        assertEquals(List.of("FAIL"), exception.getUnavailableSeats());
    }

    @Test
    void requestWithoutSeatsDoesNotCallTheProvider() {
        var event = createEvent();
        // the test script throws on an empty seat list, so a successful reservation proves it was not called
        var reservationId = reserve(event, 2, null);
        var seats = seatsInReservation(reservationId);
        assertEquals(2, seats.size());
        assertTrue(seats.stream().allMatch(Objects::isNull));
    }

    @Test
    void seatCountMustMatchTicketCount() {
        var event = createEvent();
        assertThrows(InvalidSeatSelectionException.class, () -> reserve(event, 2, List.of("A-1")));
        assertThrows(InvalidSeatSelectionException.class, () -> reserve(event, 2, List.of("A-1", "A-1")));
    }

    @Test
    void expiredReservationReleasesTheSeat() {
        var event = createEvent();
        var reservationId = reserve(event, 1, List.of("B-7"));
        var ticketIds = ticketRepository.findTicketsInReservation(reservationId).stream().map(alfio.model.Ticket::getId).toList();
        ticketReservationManager.cancelPendingReservation(reservationId, true, null);
        for (var ticketId : ticketIds) {
            assertEquals(Optional.empty(), ticketRepository.getTicketMetadata(ticketId).getSeatId());
        }
        assertTrue(ticketRepository.findTicketsInReservation(reservationId).isEmpty());
    }
}
