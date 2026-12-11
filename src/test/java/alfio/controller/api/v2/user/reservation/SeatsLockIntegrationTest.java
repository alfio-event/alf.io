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
import alfio.config.authentication.support.APITokenAuthentication;
import alfio.controller.api.ControllerConfiguration;
import alfio.controller.api.v1.admin.ReservationApiV1Controller;
import alfio.controller.api.v2.model.SeatSelectionConfiguration;
import alfio.controller.api.v2.user.EventApiV2Controller;
import alfio.extension.ExtensionService;
import alfio.manager.AdminReservationManager;
import alfio.manager.EventManager;
import alfio.manager.TicketReservationManager;
import alfio.manager.support.reservation.InvalidSeatSelectionException;
import alfio.manager.support.reservation.SeatSelectionRequiredException;
import alfio.manager.support.reservation.SeatsNotAvailableException;
import alfio.manager.system.ConfigurationManager;
import alfio.manager.user.UserManager;
import alfio.model.Event;
import alfio.model.ExtensionLog;
import alfio.model.api.v1.admin.AttendeesByCategory;
import alfio.model.api.v1.admin.TicketReservationCreationRequest;
import alfio.model.PriceContainer;
import alfio.model.Ticket;
import alfio.model.TicketCategory;
import alfio.model.metadata.AlfioMetadata;
import alfio.model.modification.ConfigurationModification;
import alfio.model.modification.DateTimeModification;
import alfio.model.modification.TicketCategoryModification;
import alfio.model.modification.TicketReservationModification;
import alfio.model.modification.TicketReservationWithOptionalCodeModification;
import alfio.model.result.ErrorCode;
import alfio.repository.EventRepository;
import alfio.repository.ExtensionLogRepository;
import alfio.repository.TicketRepository;
import alfio.repository.TicketCategoryRepository;
import alfio.repository.system.ConfigurationRepository;
import alfio.repository.user.OrganizationRepository;
import alfio.test.util.AlfioIntegrationTest;
import alfio.test.util.IntegrationTestUtil;
import alfio.util.ClockProvider;
import alfio.util.ErrorsCode;
import org.apache.commons.lang3.time.DateUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;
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
    private final AdminReservationManager adminReservationManager;
    private final ConfigurationManager configurationManager;
    private final ExtensionLogRepository extensionLogRepository;
    private final ReservationApiV1Controller reservationApiV1Controller;
    private final EventApiV2Controller eventApiV2Controller;
    private String username;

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
                             ExtensionService extensionService,
                             AdminReservationManager adminReservationManager,
                             ConfigurationManager configurationManager,
                             ExtensionLogRepository extensionLogRepository,
                             ReservationApiV1Controller reservationApiV1Controller,
                             EventApiV2Controller eventApiV2Controller) {
        this.reservationApiV1Controller = reservationApiV1Controller;
        this.eventApiV2Controller = eventApiV2Controller;
        this.adminReservationManager = adminReservationManager;
        this.configurationManager = configurationManager;
        this.extensionLogRepository = extensionLogRepository;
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
        return createEvent("default");
    }

    private Event createEvent(String... categoryNames) {
        try {
            IntegrationTestUtil.ensureMinimalConfiguration(configurationRepository);
            insertExtension(extensionService, "/seats-lock-extension.js", false, true, "SeatsLock", Stream.of("'RESERVATION_SEATS_LOCK'"));
            var clock = clockProvider.getClock();
            List<TicketCategoryModification> categories = Stream.of(categoryNames)
                .map(name -> new TicketCategoryModification(null, name, TicketCategory.TicketAccessType.INHERIT, AVAILABLE_SEATS,
                    new DateTimeModification(LocalDate.now(clock).minusDays(1), LocalTime.now(clock)),
                    new DateTimeModification(LocalDate.now(clock).plusDays(1), LocalTime.now(clock)),
                    DESCRIPTION, new BigDecimal("10.00"), false, "", false, null, null, null, null, null, 0, null, null, AlfioMetadata.empty()))
                .toList();
            var eventAndUser = initEvent(categories, organizationRepository, userManager, eventManager, eventRepository, List.of(), Event.EventFormat.IN_PERSON, PriceContainer.VatStatus.INCLUDED);
            username = eventAndUser.getRight();
            return eventAndUser.getLeft();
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
            .sorted(Comparator.comparing(Ticket::getId))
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
        // SEAT_SELECTION_REQUIRED is off by default, so a request without seats is accepted.
        // The test script throws on an empty seat list, so a successful reservation proves it was not called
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
        var ticketIds = ticketRepository.findTicketsInReservation(reservationId).stream().map(Ticket::getId).toList();
        ticketReservationManager.cancelPendingReservation(reservationId, true, null);
        for (var ticketId : ticketIds) {
            assertEquals(Optional.empty(), ticketRepository.getTicketMetadata(ticketId).getSeatId());
        }
        assertTrue(ticketRepository.findTicketsInReservation(reservationId).isEmpty());
    }

    @Test
    void requiredSeatSelectionRefusesRequestWithoutSeats() {
        var event = createEvent();
        configurationManager.saveAllEventConfiguration(event.getId(), event.getOrganizationId(),
            List.of(new ConfigurationModification(null, "SEAT_SELECTION_REQUIRED", "true")), owner(username));
        assertThrows(SeatSelectionRequiredException.class, () -> reserve(event, 1, null));
        var reservationId = reserve(event, 1, List.of("D-1"));
        assertEquals(List.of("D-1"), seatsInReservation(reservationId));
    }

    @Test
    void seatsInSeveralCategoriesAreHeldInOneReservation() {
        var event = createEvent("grandstand", "vip");
        var categories = ticketCategoryRepository.findAllTicketCategories(event.getId());
        var request = new ArrayList<TicketReservationWithOptionalCodeModification>();
        var seatsByCategory = List.of(List.of("G-1", "G-2"), List.of("V-1", "V-2"));
        for (int i = 0; i < 2; i++) {
            var line = new TicketReservationModification();
            line.setTicketCategoryId(categories.get(i).getId());
            line.setQuantity(2);
            line.setSeats(seatsByCategory.get(i));
            request.add(new TicketReservationWithOptionalCodeModification(line, Optional.empty()));
        }
        var reservationId = ticketReservationManager.createTicketReservation(event, request, List.of(), DateUtils.addDays(new Date(), 1), Optional.empty(), Locale.ENGLISH, false, null);
        var seatByCategory = new HashMap<Integer, List<String>>();
        ticketRepository.findTicketsInReservation(reservationId).stream()
            .sorted(Comparator.comparing(Ticket::getId))
            .forEach(ticket -> seatByCategory.computeIfAbsent(ticket.getCategoryId(), _ -> new ArrayList<>())
                .add(ticketRepository.getTicketMetadata(ticket.getId()).getSeatId().orElseThrow()));
        assertEquals(seatsByCategory.get(0), seatByCategory.get(categories.get(0).getId()));
        assertEquals(seatsByCategory.get(1), seatByCategory.get(categories.get(1).getId()));
    }

    @Test
    void adminApiValidatesSeatsLikeThePublicFlow() {
        var event = createEvent();
        configurationManager.saveAllEventConfiguration(event.getId(), event.getOrganizationId(),
            List.of(new ConfigurationModification(null, "SEAT_SELECTION_REQUIRED", "true")), owner(username));
        var categoryId = ticketCategoryRepository.findAllTicketCategories(event.getId()).getFirst().getId();

        var withoutSeats = createWithAdminApi(event, new AttendeesByCategory(categoryId, 1, List.of(), List.of()));
        assertEquals(400, withoutSeats.getStatusCode().value());
        assertApiError(withoutSeats.getBody(), ErrorsCode.STEP_1_SEATS_REQUIRED);

        var wrongCount = createWithAdminApi(event, new AttendeesByCategory(categoryId, 2, List.of(), List.of(), List.of("E-1")));
        assertEquals(400, wrongCount.getStatusCode().value());
        assertApiError(wrongCount.getBody(), ErrorsCode.STEP_1_INVALID_SEATS);

        var rejected = createWithAdminApi(event, new AttendeesByCategory(categoryId, 1, List.of(), List.of(), List.of("TAKEN-1")));
        assertEquals(400, rejected.getStatusCode().value());
        assertApiError(rejected.getBody(), ErrorsCode.STEP_1_SEATS_NOT_AVAILABLE);

        var accepted = createWithAdminApi(event, new AttendeesByCategory(categoryId, 2, List.of(), List.of(), List.of("E-1", "E-2")));
        assertTrue(accepted.getStatusCode().is2xxSuccessful());
        assertEquals(List.of("E-1", "E-2"), seatsInReservation(Objects.requireNonNull(accepted.getBody()).id()));
    }

    private ResponseEntity<ReservationApiV1Controller.CreationResponse> createWithAdminApi(Event event, AttendeesByCategory tickets) {
        var request = new TicketReservationCreationRequest(List.of(tickets), List.of(), null, null, null, "en", null, null);
        return reservationApiV1Controller.createTicketsReservation(event.getShortName(), request, new APITokenAuthentication(username, null, List.of()));
    }

    private static void assertApiError(ReservationApiV1Controller.CreationResponse response, String expectedError) {
        assertNotNull(response);
        var errors = response.errors().stream().map(ErrorCode::getDescription).toList();
        assertTrue(errors.contains(expectedError), () -> "expected " + expectedError + ", got " + errors);
    }

    @Test
    void publicEventExposesTheSeatPicker() {
        var event = createEvent();
        assertFalse(loadSeatSelection(event).isEnabled(), "seat selection is off by default");

        var pickerUrl = "https://seats.example.org/picker?event=" + event.getShortName();
        configurationManager.saveAllEventConfiguration(event.getId(), event.getOrganizationId(),
            List.of(new ConfigurationModification(null, "SEAT_PICKER_URL", pickerUrl)), owner(username));
        assertFalse(loadSeatSelection(event).isEnabled(), "the picker is shown only when seat selection is required");

        configurationManager.saveAllEventConfiguration(event.getId(), event.getOrganizationId(),
            List.of(new ConfigurationModification(null, "SEAT_SELECTION_REQUIRED", "true")), owner(username));
        var seatSelection = loadSeatSelection(event);
        assertTrue(seatSelection.isEnabled());
        assertEquals(pickerUrl, seatSelection.getPickerUrl());
    }

    private SeatSelectionConfiguration loadSeatSelection(Event event) {
        var response = eventApiV2Controller.getEvent(event.getShortName(), new MockHttpSession());
        return Objects.requireNonNull(response.getBody()).getSeatSelectionConfiguration();
    }

    @Test
    void cancelledTicketSendsItsSeatToTheProvider() {
        var event = createEvent();
        // the extension log outlives the test, so the seat id is unique to this run
        var keptSeat = "C-" + UUID.randomUUID();
        var releasedSeat = "C-" + UUID.randomUUID();
        var reservationId = reserve(event, 2, List.of(keptSeat, releasedSeat));
        var releasedTicketId = ticketRepository.findTicketsInReservation(reservationId).stream()
            .filter(ticket -> ticketRepository.getTicketMetadata(ticket.getId()).getSeatId().orElseThrow().equals(releasedSeat))
            .map(Ticket::getId)
            .findFirst()
            .orElseThrow();
        var result = adminReservationManager.removeTickets(event.getShortName(), reservationId, List.of(releasedTicketId), List.of(), false, false, owner(username));
        assertTrue(result.isSuccess());
        var logs = extensionLogRepository.getPage(null, "syncSeatsLock", ExtensionLog.Type.INFO.name(), 100, 0).stream()
            .map(ExtensionLog::getDescription)
            .toList();
        assertTrue(logs.contains("released seats: " + releasedSeat), "TICKET_CANCELLED did not carry the released seat: " + logs);
        assertTrue(logs.stream().noneMatch(log -> log.contains(keptSeat)));
    }
}
