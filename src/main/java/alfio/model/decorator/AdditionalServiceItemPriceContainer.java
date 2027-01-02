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
package alfio.model.decorator;

import alfio.model.*;
import alfio.util.MonetaryUtil;
import lombok.experimental.Delegate;

import java.beans.ConstructorProperties;
import java.math.BigDecimal;
import java.util.Optional;

public class AdditionalServiceItemPriceContainer implements SummaryPriceContainer {
    @Delegate(excludes = PriceContainer.class)
    private final AdditionalServiceItem additionalServiceItem;
    private final AdditionalService additionalService;
    private final String currencyCode;
    private final PromoCodeDiscount discount;
    private final VatStatus eventVatStatus;
    private final BigDecimal eventVatPercentage;

    @ConstructorProperties({"additionalServiceItem", "additionalService", "currencyCode", "discount", "eventVatStatus", "eventVatPercentage"})
    private AdditionalServiceItemPriceContainer(AdditionalServiceItem additionalServiceItem, AdditionalService additionalService, String currencyCode, PromoCodeDiscount discount, VatStatus eventVatStatus, BigDecimal eventVatPercentage) {
        this.additionalServiceItem = additionalServiceItem;
        this.additionalService = additionalService;
        this.currencyCode = currencyCode;
        this.discount = discount;
        this.eventVatStatus = eventVatStatus;
        this.eventVatPercentage = eventVatPercentage;
    }

    @Override
    public int getSrcPriceCts() {
        return Optional.ofNullable(additionalServiceItem.getSrcPriceCts()).orElse(0);
    }

    @Override
    public Optional<PromoCodeDiscount> getDiscount() {
        return Optional.ofNullable(discount).filter(d -> d.getDiscountType() != PromoCodeDiscount.DiscountType.FIXED_AMOUNT_RESERVATION);
    }

    @Override
    public String getCurrencyCode() {
        return currencyCode;
    }

    @Override
    public Optional<BigDecimal> getOptionalVatPercentage() {
        if(additionalService.vatType() == AdditionalService.VatType.INHERITED) {
            return Optional.ofNullable(eventVatPercentage);
        } else {
            return Optional.empty();
        }
    }

    @Override
    public VatStatus getVatStatus() {
        if(additionalService.vatType() == AdditionalService.VatType.INHERITED) {
            return eventVatStatus;
        } else {
            return VatStatus.NONE;
        }
    }

    @Override
    public boolean isFullyDiscounted() {
        return getDiscount().filter(d -> d.isAdditionalServiceFree(additionalService.id())).isPresent();
    }

    @Override
    public BigDecimal getTaxablePrice() {
        if(getVatStatus() == VatStatus.NONE) {
            return BigDecimal.ZERO;
        }
        return MonetaryUtil.centsToUnit(getSrcPriceCts(), getCurrencyCode()).subtract(getAppliedDiscount());
    }

    public static AdditionalServiceItemPriceContainer from(AdditionalServiceItem item, AdditionalService additionalService, PurchaseContext purchaseContext, PromoCodeDiscount discount) {
        PromoCodeDiscount discountToApply = null;
        if (isDiscountCompatible(discount, additionalService)) {
            discountToApply = discount;
        }
        return new AdditionalServiceItemPriceContainer(item, additionalService, purchaseContext.getCurrency(), discountToApply, purchaseContext.getVatStatus(), purchaseContext.getVat());
    }

    private static boolean isDiscountCompatible(PromoCodeDiscount discount, AdditionalService additionalService) {
        if (discount == null || additionalService.type() == AdditionalService.AdditionalServiceType.DONATION) {
            return false;
        }
        // an access code can give a selected additional item for free
        if (discount.isAdditionalServiceFree(additionalService.id())) {
            return true;
        }
        return discount.getCodeType() == PromoCodeDiscount.CodeType.DISCOUNT
            && discount.getDiscountType() == PromoCodeDiscount.DiscountType.PERCENTAGE;
    }
}
