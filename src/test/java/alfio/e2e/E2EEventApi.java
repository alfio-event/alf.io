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
package alfio.e2e;

import alfio.util.HttpUtils;
import alfio.util.Json;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static java.util.Map.entry;

/**
 * Creates and deletes the event of each test through the admin public API (/api/v1/admin), authenticated with the
 * API key of the organization (E2E_SERVER_APIKEY). It is much faster than filling the creation form in the browser:
 * the form itself is covered by {@link EventCreateE2ETest}.
 */
class E2EEventApi {

    private static final Logger LOGGER = LoggerFactory.getLogger(E2EEventApi.class);
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30)).build();
    private static final ZoneId TIME_ZONE = ZoneId.of("Europe/Zurich");
    // served by alf.io itself: the server downloads the event image from the URL
    private static final String IMAGE_PATH = "/resources/images/email/icon_ticket.png";

    private final String serverBaseUrl;
    private final String apiKey;

    E2EEventApi(String serverBaseUrl, String apiKey) {
        this.serverBaseUrl = serverBaseUrl;
        this.apiKey = apiKey;
    }

    /**
     * Creates the event as the creation form does: tomorrow from 10:00 to 18:00, one category on sale until the
     * event starts and, optionally, an access-restricted category ("Restricted", 5 seats).
     * The API creates the event as a draft: it must be published by the organizer.
     */
    void createEvent(AdminConsole.EventDefinition event, boolean withRestrictedCategory) {
        var begin = LocalDate.now(TIME_ZONE).plusDays(1).atTime(10, 0);
        var end = begin.withHour(18);
        // on sale since yesterday, so that the server and the browser agree that it already started
        var onSaleFrom = LocalDateTime.now(TIME_ZONE).minusDays(1);
        var categories = new ArrayList<Map<String, Object>>();
        categories.add(category(event.categoryName(), null, false, event.price(), onSaleFrom, begin));
        if (withRestrictedCategory) {
            categories.add(category("Restricted", 5, true, event.price(), onSaleFrom, begin));
        }
        var request = Map.ofEntries(
            entry("title", event.name()),
            entry("slug", event.slug()),
            entry("description", List.of(description(event.description()))),
            entry("location", Map.of(
                "fullAddress", event.location(),
                "coordinate", Map.of("latitude", "46.43", "longitude", "8.95"))),
            entry("timezone", TIME_ZONE.getId()),
            entry("startDate", begin.toString()),
            entry("endDate", end.toString()),
            entry("websiteUrl", event.websiteUrl()),
            entry("termsAndConditionsUrl", event.termsAndConditionsUrl()),
            entry("privacyPolicyUrl", event.privacyPolicyUrl()),
            entry("imageUrl", serverBaseUrl + IMAGE_PATH),
            entry("tickets", Map.of(
                "freeOfCharge", false,
                "max", event.maxTickets(),
                "currency", event.currency(),
                "taxPercentage", event.taxPercentage(),
                "taxIncludedInPrice", event.taxIncludedInPrice(),
                "paymentMethods", List.copyOf(event.paymentMethods()),
                "categories", categories)));
        send(HttpRequest.newBuilder(URI.create(serverBaseUrl + "/api/v1/admin/event/create"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(Json.toJson(request))), "create event " + event.slug());
        LOGGER.info("event {} created", event.slug());
    }

    /**
     * Deletes the event, with its reservations. Nothing happens if it doesn't exist.
     */
    void deleteEvent(String slug) {
        send(HttpRequest.newBuilder(URI.create(serverBaseUrl + "/api/v1/admin/event/" + slug)).DELETE(), "delete event " + slug);
        LOGGER.info("event {} deleted", slug);
    }

    private void send(HttpRequest.Builder builder, String description) {
        var request = builder
            .header("Authorization", "ApiKey " + apiKey)
            .timeout(Duration.ofSeconds(60))
            .build();
        try {
            var response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            if (!HttpUtils.callSuccessful(response)) {
                throw new IllegalStateException("cannot " + description + ": " + response.statusCode() + " " + response.body());
            }
        } catch (IOException e) {
            throw new IllegalStateException("cannot " + description, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while trying to " + description, e);
        }
    }

    private static Map<String, Object> category(String name,
                                                Integer maxTickets,
                                                boolean accessRestricted,
                                                String price,
                                                LocalDateTime onSaleFrom,
                                                LocalDateTime onSaleTo) {
        var category = new HashMap<String, Object>();
        category.put("name", name);
        category.put("description", List.of(description(name)));
        // null: no limit, the category takes the seats of the event
        category.put("maxTickets", maxTickets);
        category.put("accessRestricted", accessRestricted);
        category.put("price", price);
        category.put("startSellingDate", onSaleFrom.toString());
        category.put("endSellingDate", onSaleTo.toString());
        return category;
    }

    private static Map<String, String> description(String body) {
        return Map.of("lang", "en", "body", body);
    }
}
