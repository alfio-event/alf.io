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
package alfio.model.modification;

import alfio.model.PromoCodeDiscount;
import alfio.model.PromoCodeDiscount.DiscountType;
import alfio.util.MonetaryUtil;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Getter
public class PromoCodeDiscountModification {

    private final Integer organizationId;
    private final Integer eventId;
    private final String promoCode;
    private final String currencyCode;
    private final DateTimeModification start;
    private final DateTimeModification end;
    private final BigDecimal discountAmount;
    private final DiscountType discountType;
    private final List<Integer> categories;
    private final Integer utcOffset;
    private final Integer maxUsage;
    private final String description;
    private final String emailReference;
    private final PromoCodeDiscount.CodeType codeType;
    private final Integer hiddenCategoryId;
    /**
     * Additional items given for free by this code. Only supported by {@link PromoCodeDiscount.CodeType#ACCESS} codes.
     */
    private final List<Integer> additionalServiceIds;


    @JsonCreator
    public PromoCodeDiscountModification(
        @JsonProperty("organizationId") Integer organizationId,
        @JsonProperty("eventId") Integer eventId,
        @JsonProperty("promoCode") String promoCode,
        @JsonProperty("start") DateTimeModification start,
        @JsonProperty("end") DateTimeModification end,
        @JsonProperty("discountAmount") BigDecimal discountAmount,
        @JsonProperty("currencyCode") String currencyCode,
        @JsonProperty("discountType") DiscountType discountType,
        @JsonProperty("categories") List<Integer> categories,
        @JsonProperty("utcOffset") Integer utcOffset,
        @JsonProperty("maxUsage") Integer maxUsage,
        @JsonProperty("description") String description,
        @JsonProperty("emailReference") String emailReference,
        @JsonProperty("codeType") PromoCodeDiscount.CodeType codeType,
        @JsonProperty("hiddenCategoryId") Integer hiddenCategoryId,
        @JsonProperty("additionalServiceIds") List<Integer> additionalServiceIds) {

        this.organizationId = organizationId;
        this.eventId = eventId;
        this.promoCode = promoCode;
        this.start = start;
        this.end = end;
        this.discountAmount = discountAmount;
        this.currencyCode = currencyCode;
        this.discountType = discountType;
        this.categories = filterNonNull(categories);
        this.utcOffset = utcOffset;
        this.maxUsage = maxUsage;
        this.description = description;
        this.emailReference = emailReference;
        this.codeType = Optional.ofNullable(codeType).orElse(PromoCodeDiscount.CodeType.DISCOUNT);
        this.hiddenCategoryId = hiddenCategoryId;
        this.additionalServiceIds = filterNonNull(additionalServiceIds);
    }

    private static List<Integer> filterNonNull(List<Integer> values) {
        return Optional.ofNullable(values)
            .map(l -> l.stream().filter(Objects::nonNull).toList())
            .orElse(List.of());
    }

    private int getDiscountAsPercent() {
        return Optional.ofNullable(discountAmount).map(BigDecimal::intValue).orElse(0);
    }

    private int getDiscountInCents(String currencyCode) {
        return MonetaryUtil.unitToCents(discountAmount, currencyCode);
    }

    public int getDiscountValue() {
        if(codeType != PromoCodeDiscount.CodeType.DISCOUNT) {
            return 0;
        }
        if(discountType == DiscountType.PERCENTAGE) {
            return getDiscountAsPercent();
        }
        return getDiscountInCents(currencyCode);
    }
}
