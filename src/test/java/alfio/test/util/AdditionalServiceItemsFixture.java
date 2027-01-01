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
package alfio.test.util;

import alfio.manager.AdditionalServiceManager;
import alfio.manager.TicketReservationManager;
import alfio.manager.payment.PaymentSpecification;
import alfio.manager.support.PaymentResult;
import alfio.model.*;
import alfio.model.metadata.AlfioMetadata;
import alfio.model.modification.*;
import alfio.model.transaction.PaymentProxy;
import alfio.model.transaction.StaticPaymentMethods;
import alfio.util.ClockProvider;
import org.apache.commons.lang3.time.DateUtils;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.*;

import static alfio.test.util.IntegrationTestUtil.AVAILABLE_SEATS;
import static alfio.test.util.IntegrationTestUtil.DESCRIPTION;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Helpers for integration tests which need confirmed reservations containing additional services
 */
public final class AdditionalServiceItemsFixture {

    public static final int LIMITED_QUANTITY = 10;
    public static final int UNLIMITED_QUANTITY = -1;

    private AdditionalServiceItemsFixture() {
    }

    public static List<TicketCategoryModification> defaultCategories() {
        return List.of(
            new TicketCategoryModification(null, "default", TicketCategory.TicketAccessType.INHERIT, AVAILABLE_SEATS,
                new DateTimeModification(LocalDate.now(ClockProvider.clock()).minusDays(1), LocalTime.now(ClockProvider.clock())),
                new DateTimeModification(LocalDate.now(ClockProvider.clock()).plusDays(1), LocalTime.now(ClockProvider.clock())),
                DESCRIPTION, BigDecimal.TEN, false,
                "", false, null, null, null, null, null, 0, null, null, AlfioMetadata.empty())
        );
    }

    public static EventModification.AdditionalService insertAdditionalService(AdditionalServiceManager additionalServiceManager,
                                                                              Event event,
                                                                              int availableQuantity) {
        var request = new EventModification.AdditionalService(
            null,
            BigDecimal.ONE,
            true,
            1,
            availableQuantity,
            2,
            DateTimeModification.fromZonedDateTime(ZonedDateTime.now(ClockProvider.clock()).minusDays(1)),
            DateTimeModification.fromZonedDateTime(ZonedDateTime.now(ClockProvider.clock()).plusDays(1)),
            BigDecimal.ZERO,
            AdditionalService.VatType.INHERITED,
            List.of(),
            List.of(new EventModification.AdditionalServiceText(null, "en", "title", AdditionalServiceText.TextType.TITLE)),
            List.of(new EventModification.AdditionalServiceText(null, "en", "description", AdditionalServiceText.TextType.DESCRIPTION)),
            AdditionalService.AdditionalServiceType.SUPPLEMENT,
            AdditionalService.SupplementPolicy.OPTIONAL_UNLIMITED_AMOUNT, null, null
        );
        return additionalServiceManager.insertAdditionalService(event, request);
    }

    /**
     * Creates a reservation for one ticket and one item of each of the given additional services,
     * then confirms it as paid offline
     */
    public static String createConfirmedReservation(TicketReservationManager ticketReservationManager,
                                                    Event event,
                                                    int categoryId,
                                                    String username,
                                                    List<Integer> additionalServiceIds) {
        return createConfirmedReservation(ticketReservationManager, event, categoryId, username, additionalServiceIds, 1);
    }

    /**
     * Creates a reservation for the given number of tickets, with one item of each of the given additional services
     * for each ticket, then confirms it as paid offline
     */
    public static String createConfirmedReservation(TicketReservationManager ticketReservationManager,
                                                    Event event,
                                                    int categoryId,
                                                    String username,
                                                    List<Integer> additionalServiceIds,
                                                    int ticketQuantity) {
        var ticketModification = new TicketReservationModification();
        ticketModification.setQuantity(ticketQuantity);
        ticketModification.setTicketCategoryId(categoryId);
        var tickets = new TicketReservationWithOptionalCodeModification(ticketModification, Optional.empty());

        var additionalServices = additionalServiceIds.stream()
            .map(id -> {
                var modification = new AdditionalServiceReservationModification();
                modification.setAdditionalServiceId(id);
                modification.setQuantity(ticketQuantity);
                return new ASReservationWithOptionalCodeModification(modification, Optional.empty());
            })
            .toList();

        String reservationId = ticketReservationManager.createTicketReservation(event, List.of(tickets), additionalServices,
            DateUtils.addDays(new Date(), 1), Optional.empty(), Locale.ENGLISH, false, null);
        var reservationCost = ticketReservationManager.totalReservationCostWithVAT(reservationId).getLeft();
        var specification = new PaymentSpecification(reservationId, null, null, reservationCost.getPriceWithVAT(),
            event, "email@example.com", new CustomerName("full name", "full", "name", event.mustUseFirstAndLastName()),
            "billing address", null, Locale.ENGLISH, true, false, null, "IT", "123456", PriceContainer.VatStatus.INCLUDED, true, false);
        PaymentResult result = ticketReservationManager.performPayment(specification, reservationCost, PaymentProxy.OFFLINE, StaticPaymentMethods.BANK_TRANSFER, null);
        assertTrue(result.isSuccessful());
        ticketReservationManager.confirmOfflinePayment(event, reservationId, null, username);
        return reservationId;
    }

    /**
     * Defines an additional field for the given additional service and stores a value for each item of the reservation
     */
    public static void insertFieldValues(NamedParameterJdbcTemplate jdbcTemplate,
                                         Event event,
                                         int additionalServiceId,
                                         String reservationId) {
        var params = new MapSqlParameterSource("eventId", event.getId())
            .addValue("organizationId", event.getOrganizationId())
            .addValue("additionalServiceId", additionalServiceId)
            .addValue("fieldName", "field-" + additionalServiceId)
            .addValue("reservationId", reservationId);
        Long configurationId = jdbcTemplate.queryForObject("""
            insert into purchase_context_field_configuration(event_id_fk, field_name, field_order, field_type, field_required, context, additional_service_id, organization_id_fk)\
             values (:eventId, :fieldName, 0, 'input:text', false, 'ADDITIONAL_SERVICE', :additionalServiceId, :organizationId) returning id\
            """, params, Long.class);
        jdbcTemplate.update("""
            insert into purchase_context_field_value(context, additional_service_item_id_fk, field_configuration_id_fk, field_value, organization_id_fk)\
             select 'ADDITIONAL_SERVICE', id, :configurationId, 'value', :organizationId from additional_service_item\
             where tickets_reservation_uuid = :reservationId and additional_service_id_fk = :additionalServiceId\
            """, params.addValue("configurationId", configurationId));
    }

    public static int countFieldValues(NamedParameterJdbcTemplate jdbcTemplate, int additionalServiceId) {
        Integer count = jdbcTemplate.queryForObject("""
            select count(*) from purchase_context_field_value fv\
             join purchase_context_field_configuration fc on fc.id = fv.field_configuration_id_fk\
             where fc.additional_service_id = :additionalServiceId\
            """, new MapSqlParameterSource("additionalServiceId", additionalServiceId), Integer.class);
        return Objects.requireNonNull(count);
    }

    public static List<Map<String, Object>> itemsOfService(NamedParameterJdbcTemplate jdbcTemplate, int additionalServiceId) {
        return jdbcTemplate.queryForList("select status, tickets_reservation_uuid, ticket_id_fk from additional_service_item where additional_service_id_fk = :id",
            new MapSqlParameterSource("id", additionalServiceId));
    }

    public static int countItemsWithStatus(NamedParameterJdbcTemplate jdbcTemplate, int additionalServiceId, String status) {
        Integer count = jdbcTemplate.queryForObject("select count(*) from additional_service_item where additional_service_id_fk = :id and status = :status",
            new MapSqlParameterSource("id", additionalServiceId).addValue("status", status), Integer.class);
        return Objects.requireNonNull(count);
    }
}
