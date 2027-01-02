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
import alfio.model.PromoCodeUsageResult;
import alfio.model.modification.PromoCodeDiscountModification;
import alfio.model.modification.PromoCodeDiscountWithFormattedTimeAndAmount;
import alfio.repository.EventRepository;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Validate;
import org.springframework.util.Assert;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/admin/api")
public class PromoCodeDiscountApiController {

    private final EventRepository eventRepository;
    private final EventManager eventManager;
    private final PromoCodeRequestManager promoCodeRequestManager;
    private final AccessService accessService;

    public PromoCodeDiscountApiController(EventRepository eventRepository, EventManager eventManager, PromoCodeRequestManager promoCodeRequestManager, AccessService accessService) {
        this.eventRepository = eventRepository;
        this.eventManager = eventManager;
        this.promoCodeRequestManager = promoCodeRequestManager;
        this.accessService = accessService;
    }

    @PostMapping("/promo-code")
    public void addPromoCode(@RequestBody PromoCodeDiscountModification promoCode, Principal principal) {
        Integer eventId = promoCode.getEventId();
        Integer organizationId = promoCode.getOrganizationId();
        ZoneId zoneId = zoneIdFromEventId(eventId, promoCode.getUtcOffset());
        accessService.checkAccessToPromoCodeEventOrganization(principal, eventId, organizationId);

        if(eventId != null && PromoCodeDiscount.supportsCurrencyCode(promoCode.getCodeType(), promoCode.getDiscountType())) {
            String eventCurrencyCode = eventRepository.getEventCurrencyCode(eventId);
            Validate.isTrue(eventCurrencyCode.equals(promoCode.getCurrencyCode()), "Currency code does not match");
        }

        int discount = promoCode.getDiscountValue();

        var additionalServiceIds = promoCode.getAdditionalServiceIds();
        if (!additionalServiceIds.isEmpty()) {
            Validate.notNull(eventId, "Additional items require an event-level code");
            accessService.checkAdditionalServicesOwnership(principal, eventId, additionalServiceIds);
        }

        eventManager.addPromoCode(promoCode.getPromoCode(), eventId, organizationId, promoCode.getStart().toZonedDateTime(zoneId),
            promoCode.getEnd().toZonedDateTime(zoneId), discount, promoCode.getDiscountType(), promoCode.getCategories(), promoCode.getMaxUsage(),
            promoCode.getDescription(), promoCode.getEmailReference(), promoCode.getCodeType(), promoCode.getHiddenCategoryId(), promoCode.getCurrencyCode(),
            additionalServiceIds);
    }

    @PostMapping("/promo-code/{promoCodeId}")
    public void updatePromoCode(@PathVariable int promoCodeId,
                                @RequestBody PromoCodeDiscountModification promoCode,
                                Principal principal) {
        PromoCodeDiscount pcd = promoCodeRequestManager.findById(promoCodeId).orElseThrow();
        Assert.isTrue(Objects.equals(promoCode.getEventId(), pcd.getEventId()), "Event id does not match");
        Assert.isTrue(Objects.equals(promoCode.getOrganizationId(), pcd.getOrganizationId()), "Organization id does not match");

        accessService.checkAccessToPromoCodeEventOrganization(principal, promoCode.getEventId(), promoCode.getOrganizationId());

        ZoneId zoneId = zoneIdFromEventId(pcd.getEventId(), promoCode.getUtcOffset());
        var additionalServiceIds = promoCode.getAdditionalServiceIds();
        if (!additionalServiceIds.isEmpty()) {
            Validate.notNull(pcd.getEventId(), "Additional items require an event-level code");
            // the stored ones have been checked when they were added, and might have been deleted from the event since
            var addedIds = additionalServiceIds.stream().filter(id -> !pcd.getAdditionalServiceIds().contains(id)).toList();
            accessService.checkAdditionalServicesOwnership(principal, pcd.getEventId(), addedIds);
        }
        eventManager.updatePromoCode(promoCodeId, promoCode.getStart().toZonedDateTime(zoneId),
            promoCode.getEnd().toZonedDateTime(zoneId), promoCode.getMaxUsage(), promoCode.getCategories(),
            promoCode.getDescription(), promoCode.getEmailReference(), promoCode.getHiddenCategoryId(),
            additionalServiceIds);
    }

    private ZoneId zoneIdFromEventId(Integer eventId, Integer utcOffset) {
        if(eventId != null) {
            return eventRepository.getZoneIdByEventId(eventId);
        } else {
            return ZoneId.ofOffset("UTC", ZoneOffset.ofTotalSeconds(utcOffset != null ? utcOffset : 0));
        }
    }

    @GetMapping("/events/{eventId}/promo-code")
    public List<PromoCodeDiscountWithFormattedTimeAndAmount> listPromoCodeInEvent(@PathVariable int eventId, Principal principal) {
        accessService.checkEventOwnership(principal, eventId);
        return eventManager.findPromoCodesInEvent(eventId);
    }

    @GetMapping("/organization/{organizationId}/promo-code")
    public List<PromoCodeDiscountWithFormattedTimeAndAmount> listPromoCodeInOrganization(@PathVariable int organizationId,
                                                                                         Principal principal) {
        accessService.checkOrganizationOwnership(principal, organizationId);
        return eventManager.findPromoCodesInOrganization(organizationId);
    }
    
    @DeleteMapping("/promo-code/{promoCodeId}")
    public void removePromoCode(@PathVariable int promoCodeId, Principal principal) {
        accessService.checkAccessToPromoCode(principal, promoCodeId);
        eventManager.deletePromoCode(promoCodeId);
    }
    
    @PostMapping("/promo-code/{promoCodeId}/disable")
    public void disablePromoCode(@PathVariable int promoCodeId, Principal principal) {
        accessService.checkAccessToPromoCode(principal, promoCodeId);
        promoCodeRequestManager.disablePromoCode(promoCodeId);
    }
    
    @GetMapping("/promo-code/{promoCodeId}/count-use")
    public int countPromoCodeUse(@PathVariable int promoCodeId, Principal principal) {
        accessService.checkAccessToPromoCode(principal, promoCodeId);
        return promoCodeRequestManager.countUsage(promoCodeId);
    }

    @GetMapping("/promo-code/{promoCodeId}/detailed-usage")
    public List<PromoCodeUsageResult> retrieveDetailedUsage(@PathVariable int promoCodeId,
                                                            @RequestParam(value = "eventShortName", required = false) String eventShortName,
                                                            Principal principal) {
        Integer eventId = null;
        if (StringUtils.isNotBlank(eventShortName)) {
            eventId = eventManager.getEventAndOrganizationId(eventShortName, principal.getName()).getId();
        }
        accessService.checkAccessToPromoCode(principal, promoCodeId);
        return promoCodeRequestManager.retrieveDetailedUsage(promoCodeId, eventId);
    }

}
