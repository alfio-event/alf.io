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
package alfio.manager;

import alfio.TestConfiguration;
import alfio.config.DataSourceConfiguration;
import alfio.config.Initializer;
import alfio.manager.support.AdditionalServiceInUseException;
import alfio.manager.user.UserManager;
import alfio.model.Event;
import alfio.model.PurchaseContext.PurchaseContextType;
import alfio.model.system.ConfigurationKeys;
import alfio.repository.EventRepository;
import alfio.repository.PurchaseContextFieldRepository;
import alfio.repository.TicketCategoryRepository;
import alfio.repository.system.ConfigurationRepository;
import alfio.repository.user.OrganizationRepository;
import alfio.test.util.AlfioIntegrationTest;
import alfio.util.BaseIntegrationTest;
import org.apache.commons.lang3.tuple.Pair;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;

import java.util.List;

import static alfio.test.util.AdditionalServiceItemsFixture.*;
import static alfio.test.util.IntegrationTestUtil.ensureMinimalConfiguration;
import static alfio.test.util.IntegrationTestUtil.initEvent;
import static org.junit.jupiter.api.Assertions.*;

@AlfioIntegrationTest
@ContextConfiguration(classes = {DataSourceConfiguration.class, TestConfiguration.class})
@ActiveProfiles({Initializer.PROFILE_DEV, Initializer.PROFILE_DISABLE_JOBS, Initializer.PROFILE_INTEGRATION_TEST})
class AdditionalServiceDeleteIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private ConfigurationRepository configurationRepository;
    @Autowired
    private OrganizationRepository organizationRepository;
    @Autowired
    private UserManager userManager;
    @Autowired
    private EventManager eventManager;
    @Autowired
    private EventRepository eventRepository;
    @Autowired
    private TicketCategoryRepository ticketCategoryRepository;
    @Autowired
    private TicketReservationManager ticketReservationManager;
    @Autowired
    private AdminReservationManager adminReservationManager;
    @Autowired
    private AdditionalServiceManager additionalServiceManager;
    @Autowired
    private PurchaseContextFieldRepository purchaseContextFieldRepository;
    @Autowired
    private NamedParameterJdbcTemplate jdbcTemplate;

    private Event event;
    private String username;
    private int categoryId;
    private int limitedServiceId;
    private int unlimitedServiceId;

    @BeforeEach
    void setUp() {
        ensureMinimalConfiguration(configurationRepository);
        Pair<Event, String> eventAndUser = initEvent(defaultCategories(), organizationRepository, userManager, eventManager, eventRepository);
        event = eventAndUser.getLeft();
        username = eventAndUser.getRight();
        categoryId = ticketCategoryRepository.findAllTicketCategories(event.getId()).get(0).getId();
        limitedServiceId = insertAdditionalService(additionalServiceManager, event, LIMITED_QUANTITY).getId();
        unlimitedServiceId = insertAdditionalService(additionalServiceManager, event, UNLIMITED_QUANTITY).getId();
    }

    @Test
    void adminCancellationKeepsHistoryAndRestoresCapacity() {
        String reservationId = createReservationWithFieldValues();
        var ticketIds = jdbcTemplate.queryForList("select distinct ticket_id_fk from additional_service_item where tickets_reservation_uuid = :id",
            new MapSqlParameterSource("id", reservationId), Integer.class);
        assertEquals(1, ticketIds.size());
        assertNotNull(ticketIds.get(0));
        assertEquals(2, purchaseContextFieldRepository.findAdditionalServicesValueByTicketIds(ticketIds).size());

        var result = adminReservationManager.removeReservation(PurchaseContextType.event, event.getShortName(), reservationId, false, false, false, username);
        assertTrue(result.isSuccess());

        // the cancelled items are kept, still bound to the reservation, together with their field values
        var cancelledItems = jdbcTemplate.queryForList("select additional_service_id_fk from additional_service_item where tickets_reservation_uuid = :id and status = 'CANCELLED'",
            new MapSqlParameterSource("id", reservationId), Integer.class);
        assertEquals(2, cancelledItems.size());
        assertTrue(cancelledItems.containsAll(List.of(limitedServiceId, unlimitedServiceId)));
        assertEquals(1, countFieldValues(jdbcTemplate, limitedServiceId));
        assertEquals(1, countFieldValues(jdbcTemplate, unlimitedServiceId));
        // the released ticket can be sold again: its next holder must not see the values of the cancelled items
        assertTrue(itemsOfService(jdbcTemplate, limitedServiceId).stream().allMatch(item -> item.get("ticket_id_fk") == null));
        assertTrue(purchaseContextFieldRepository.findAdditionalServicesValueByTicketIds(ticketIds).isEmpty());
        assertTrue(purchaseContextFieldRepository.findNameAndValue(ticketIds.get(0)).isEmpty());
        // a new FREE item compensates the cancelled one, so the whole capacity is available again
        assertEquals(LIMITED_QUANTITY, countItemsWithStatus(jdbcTemplate, limitedServiceId, "FREE"));
        // nothing to compensate for unlimited services
        assertEquals(1, itemsOfService(jdbcTemplate, unlimitedServiceId).size());

        // the capacity is stable when the additional service is saved again
        var limitedService = additionalServiceManager.getOptionalById(limitedServiceId, event.getId()).orElseThrow();
        assertEquals(0, additionalServiceManager.restoreCapacity(event, limitedService));
        assertEquals(LIMITED_QUANTITY, countItemsWithStatus(jdbcTemplate, limitedServiceId, "FREE"));
    }

    @Test
    void deleteAdditionalServiceAfterAdminCancellation() {
        String reservationId = createReservationWithFieldValues();
        assertTrue(adminReservationManager.removeReservation(PurchaseContextType.event, event.getShortName(), reservationId, false, false, false, username).isSuccess());

        additionalServiceManager.deleteAdditionalService(limitedServiceId, event.getId());
        additionalServiceManager.deleteAdditionalService(unlimitedServiceId, event.getId());

        assertTrue(itemsOfService(jdbcTemplate, limitedServiceId).isEmpty());
        assertTrue(itemsOfService(jdbcTemplate, unlimitedServiceId).isEmpty());
        assertTrue(additionalServiceManager.getOptionalById(limitedServiceId, event.getId()).isEmpty());
        assertTrue(additionalServiceManager.getOptionalById(unlimitedServiceId, event.getId()).isEmpty());
    }

    @Test
    void deleteAdditionalServiceWithItemsLeftCancelledByPreviousVersions() {
        String reservationId = createReservationWithFieldValues();
        // simulate the effect of an admin cancellation before the fix: items and reservation marked as CANCELLED
        var params = new MapSqlParameterSource("reservationId", reservationId);
        jdbcTemplate.update("update tickets_reservation set status = 'CANCELLED' where id = :reservationId", params);
        jdbcTemplate.update("update additional_service_item set status = 'CANCELLED' where tickets_reservation_uuid = :reservationId", params);

        additionalServiceManager.deleteAdditionalService(limitedServiceId, event.getId());

        assertTrue(itemsOfService(jdbcTemplate, limitedServiceId).isEmpty());
        assertEquals(0, countFieldValues(jdbcTemplate, limitedServiceId));
        assertTrue(additionalServiceManager.getOptionalById(limitedServiceId, event.getId()).isEmpty());
    }

    @Test
    void deleteAdditionalServiceDoesNotTouchOtherServices() {
        int otherLimitedServiceId = insertAdditionalService(additionalServiceManager, event, LIMITED_QUANTITY).getId();
        assertEquals(LIMITED_QUANTITY, countItemsWithStatus(jdbcTemplate, otherLimitedServiceId, "FREE"));

        additionalServiceManager.deleteAdditionalService(limitedServiceId, event.getId());

        assertTrue(itemsOfService(jdbcTemplate, limitedServiceId).isEmpty());
        assertEquals(LIMITED_QUANTITY, countItemsWithStatus(jdbcTemplate, otherLimitedServiceId, "FREE"));
    }

    @Test
    void deleteAdditionalServiceWithActivePurchasesIsRefused() {
        createConfirmedReservation(ticketReservationManager, event, categoryId, username, List.of(limitedServiceId));
        assertEquals(1, countItemsWithStatus(jdbcTemplate, limitedServiceId, "ACQUIRED"));

        assertThrows(AdditionalServiceInUseException.class,
            () -> additionalServiceManager.deleteAdditionalService(limitedServiceId, event.getId()));

        assertTrue(additionalServiceManager.getOptionalById(limitedServiceId, event.getId()).isPresent());
        assertEquals(1, countItemsWithStatus(jdbcTemplate, limitedServiceId, "ACQUIRED"));
        assertEquals(LIMITED_QUANTITY - 1, countItemsWithStatus(jdbcTemplate, limitedServiceId, "FREE"));
    }

    @Test
    void ticketRemovedByAdminDoesNotKeepTheAnswersOfThePreviousHolder() {
        String reservationId = createReservationWithTwoTickets();
        var tickets = ticketReservationManager.findTicketsInReservation(reservationId);
        int removedTicketId = tickets.get(0).getId();
        int otherTicketId = tickets.get(1).getId();

        assertTrue(adminReservationManager.removeTickets(event.getShortName(), reservationId, List.of(removedTicketId), List.of(), false, false, username).isSuccess());

        assertTicketReleasedWithoutAnswers(reservationId, removedTicketId, otherTicketId);
    }

    @Test
    void ticketReleasedByHolderDoesNotKeepTheirAnswers() {
        String reservationId = createReservationWithTwoTickets();
        // only free tickets can be released by their holder
        configurationRepository.insert(ConfigurationKeys.ALLOW_FREE_TICKETS_CANCELLATION.name(), "true", "");
        jdbcTemplate.update("update ticket set final_price_cts = 0 where tickets_reservation_id = :id", new MapSqlParameterSource("id", reservationId));
        var tickets = ticketReservationManager.findTicketsInReservation(reservationId);

        ticketReservationManager.releaseTicket(event, ticketReservationManager.findById(reservationId).orElseThrow(), tickets.get(0));

        assertTicketReleasedWithoutAnswers(reservationId, tickets.get(0).getId(), tickets.get(1).getId());
    }

    private String createReservationWithTwoTickets() {
        String reservationId = createConfirmedReservation(ticketReservationManager, event, categoryId, username, List.of(limitedServiceId), 2);
        insertFieldValues(jdbcTemplate, event, limitedServiceId, reservationId);
        ticketReservationManager.findTicketsInReservation(reservationId)
            .forEach(ticket -> assertEquals(1, purchaseContextFieldRepository.findNameAndValue(ticket.getId()).size()));
        return reservationId;
    }

    private void assertTicketReleasedWithoutAnswers(String reservationId, int releasedTicketId, int otherTicketId) {
        // the released ticket can be sold again: its next holder must not see the answers
        assertTrue(purchaseContextFieldRepository.findAdditionalServicesValueByTicketIds(List.of(releasedTicketId)).isEmpty());
        assertTrue(purchaseContextFieldRepository.findNameAndValue(releasedTicketId).isEmpty());
        // the other ticket is not affected
        assertEquals(1, purchaseContextFieldRepository.findNameAndValue(otherTicketId).size());
        // both items have been paid: they still belong to the reservation
        var items = itemsOfService(jdbcTemplate, limitedServiceId).stream()
            .filter(item -> reservationId.equals(item.get("tickets_reservation_uuid")))
            .toList();
        assertEquals(2, items.size());
        assertTrue(items.stream().allMatch(item -> "ACQUIRED".equals(item.get("status"))));
        assertEquals(LIMITED_QUANTITY - 2, countItemsWithStatus(jdbcTemplate, limitedServiceId, "FREE"));
    }

    private String createReservationWithFieldValues() {
        String reservationId = createConfirmedReservation(ticketReservationManager, event, categoryId, username, List.of(limitedServiceId, unlimitedServiceId));
        insertFieldValues(jdbcTemplate, event, limitedServiceId, reservationId);
        insertFieldValues(jdbcTemplate, event, unlimitedServiceId, reservationId);
        assertEquals(1, countFieldValues(jdbcTemplate, limitedServiceId));
        assertEquals(1, countFieldValues(jdbcTemplate, unlimitedServiceId));
        assertEquals(1, countItemsWithStatus(jdbcTemplate, limitedServiceId, "ACQUIRED"));
        assertEquals(1, countItemsWithStatus(jdbcTemplate, unlimitedServiceId, "ACQUIRED"));
        return reservationId;
    }
}
