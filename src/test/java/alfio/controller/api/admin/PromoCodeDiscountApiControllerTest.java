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
package alfio.controller.api.admin;

import alfio.manager.AccessService;
import alfio.manager.EventManager;
import alfio.manager.PromoCodeRequestManager;
import alfio.model.PromoCodeDiscount;
import alfio.model.modification.PromoCodeDiscountModification;
import alfio.repository.EventRepository;
import alfio.util.Json;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.security.Principal;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Additional items given for free by an access code")
class PromoCodeDiscountApiControllerTest {

    private static final int PROMO_CODE_ID = 1;
    private static final int EVENT_ID = 2;
    private static final int ORGANIZATION_ID = 3;
    private static final int STORED_ITEM = 10;
    private static final int OTHER_ITEM = 11;

    private final Principal principal = mock(Principal.class);
    private final EventManager eventManager = mock(EventManager.class);
    private final AccessService accessService = mock(AccessService.class);
    private PromoCodeDiscountApiController controller;

    @BeforeEach
    void setUp() {
        var eventRepository = mock(EventRepository.class);
        when(eventRepository.getZoneIdByEventId(EVENT_ID)).thenReturn(ZoneId.of("Europe/Zurich"));
        var existing = mock(PromoCodeDiscount.class);
        when(existing.getEventId()).thenReturn(EVENT_ID);
        when(existing.getOrganizationId()).thenReturn(ORGANIZATION_ID);
        when(existing.getAdditionalServiceIds()).thenReturn(Set.of(STORED_ITEM));
        var promoCodeRequestManager = mock(PromoCodeRequestManager.class);
        when(promoCodeRequestManager.findById(PROMO_CODE_ID)).thenReturn(Optional.of(existing));
        controller = new PromoCodeDiscountApiController(eventRepository, eventManager, promoCodeRequestManager, accessService);
    }

    @Test
    @DisplayName("a code can be updated after one of its items has been deleted from the event")
    void storedItemsAreNotCheckedAgain() {
        controller.updatePromoCode(PROMO_CODE_ID, modification(STORED_ITEM), principal);
        verify(accessService).checkAdditionalServicesOwnership(principal, EVENT_ID, List.of());
        verify(eventManager).updatePromoCode(eq(PROMO_CODE_ID), any(), any(), any(), any(), any(), any(), any(), eq(List.of(STORED_ITEM)));
    }

    @Test
    @DisplayName("an item which is added to the code must belong to the event")
    void addedItemsAreChecked() {
        doThrow(new IllegalStateException("not allowed")).when(accessService).checkAdditionalServicesOwnership(principal, EVENT_ID, List.of(OTHER_ITEM));
        var modification = modification(STORED_ITEM, OTHER_ITEM);
        assertThrows(IllegalStateException.class, () -> controller.updatePromoCode(PROMO_CODE_ID, modification, principal));
        verify(eventManager, never()).updatePromoCode(anyInt(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    private static PromoCodeDiscountModification modification(Integer... additionalServiceIds) {
        return Json.fromJson("""
            {
                "eventId": %d,
                "organizationId": %d,
                "start": {"date": "2027-01-01", "time": "00:00"},
                "end": {"date": "2027-01-31", "time": "00:00"},
                "additionalServiceIds": %s
            }""".formatted(EVENT_ID, ORGANIZATION_ID, Json.toJson(List.of(additionalServiceIds))), PromoCodeDiscountModification.class);
    }
}
