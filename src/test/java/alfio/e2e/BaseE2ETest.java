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

import alfio.config.Initializer;
import alfio.model.transaction.PaymentProxy;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.Timeout;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;

import java.util.EnumSet;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Each test runs on its own browser session, against its own event. The event is created through the admin
 * public API before the test, published by the organizer, and deleted through the API afterwards. Creating it
 * through the form is covered by {@link EventCreateE2ETest}.
 * <p>
 * E2E tests are excluded from the regular build. Run them with "./gradlew e2eTest".
 * For testing with browserstack you need to set the following ENV Variables:
 * BROWSERSTACK_USERNAME
 * BROWSERSTACK_ACCESS_KEY
 * BROWSERSTACK_PROJECT_NAME
 * BROWSERSTACK_BUILD_NAME
 * E2E_SERVER_URL
 * E2E_ADMIN_USERNAME
 * E2E_ADMIN_PASSWORD
 * E2E_SERVER_APIKEY: API key (ROLE_API_CLIENT) of the organization the events are created in, the same one E2E_ORGANIZATION selects
 * E2E_ORGANIZATION (optional, defaults to the first organization available to the admin user)
 * E2E_BROWSER: chrome
 * <p>
 * The organization must have the payment providers required by the tests configured (see {@link #requiredPaymentProxies()}).
 */
@ContextConfiguration(classes = { E2EConfiguration.class })
@ActiveProfiles(value = {Initializer.PROFILE_DEV, Initializer.PROFILE_DISABLE_JOBS, Initializer.PROFILE_INTEGRATION_TEST, "e2e"})
// @Tag is inherited by the subclasses: E2E tests run only through the "e2eTest" Gradle task
@Tag(BaseE2ETest.E2E_TAG)
@SpringBootTest
@Timeout(value = 10L, unit = TimeUnit.MINUTES)
abstract class BaseE2ETest {

    private static final Logger LOGGER = LoggerFactory.getLogger(BaseE2ETest.class);
    static final String E2E_TAG = "e2e";

    static final boolean CI_RUN = "true".equals(System.getenv("E2E_CI_RUN"));
    static final String CATEGORY_NAME = "Standard";

    @Autowired
    private BrowserWebDriver.Factory browserWebDriverFactory;
    @Autowired
    private Environment environment;

    private BrowserWebDriver browserWebDriver;
    private E2EEventApi eventApi;
    private boolean eventSubmitted;

    protected String slug;
    protected AdminConsole adminConsole;
    protected ReservationFlow reservationFlow;

    @BeforeEach
    void setUpEvent(TestInfo testInfo) {
        var serverBaseUrl = environment.getRequiredProperty("e2e.server.url");
        slug = "e2e-" + UUID.randomUUID();
        //
        // the event is created before opening the browser: if the server is not available, no session is wasted
        eventApi = new E2EEventApi(serverBaseUrl, environment.getRequiredProperty("e2e.server.apikey"));
        eventSubmitted = true;
        eventApi.createEvent(eventDefinition(slug), withRestrictedCategory());
        browserWebDriver = browserWebDriverFactory.create(getClass().getSimpleName() + "." + testInfo.getTestMethod().orElseThrow().getName());
        adminConsole = new AdminConsole(browserWebDriver,
            serverBaseUrl,
            environment.getRequiredProperty("e2e.admin.username"),
            environment.getRequiredProperty("e2e.admin.password"),
            environment.getProperty("e2e.organization"));
        reservationFlow = new ReservationFlow(browserWebDriver,
            serverBaseUrl + "/event/" + slug,
            environment.getProperty("e2e.email", "noreply@example.org"));
        //
        // the API creates a draft, and the API key cannot publish it: the organizer does
        adminConsole.login();
        adminConsole.publishEventWithApi(slug);
        // the test starts as an anonymous user
        browserWebDriver.driver.manage().deleteAllCookies();
    }

    /**
     * If the test has already failed, JUnit reports the errors thrown here as suppressed,
     * so the original failure is not hidden.
     */
    @AfterEach
    void deleteEvent() {
        try {
            if (browserWebDriver != null) {
                browserWebDriver.driver.quit();
            }
        } finally {
            if (eventSubmitted) {
                eventApi.deleteEvent(slug);
            }
        }
    }

    /**
     * The attendee's flow for an event created by the test itself, in the same browser session
     */
    protected ReservationFlow reservationFlowFor(String eventSlug) {
        return new ReservationFlow(browserWebDriver,
            environment.getRequiredProperty("e2e.server.url") + "/event/" + eventSlug,
            environment.getProperty("e2e.email", "noreply@example.org"));
    }

    /**
     * Deletes, through the API, an event created by the test itself. Errors are logged: the event might not exist.
     */
    protected void deleteEventIfExists(String eventSlug) {
        try {
            eventApi.deleteEvent(eventSlug);
        } catch (RuntimeException e) {
            LOGGER.debug("event {} not deleted", eventSlug, e);
        }
    }

    /**
     * Short identifier, unique to the current test, for the data created by the test (messages, notes...)
     */
    protected String uniqueId() {
        return slug.substring(4, 12);
    }

    /**
     * Payment methods enabled on the event. Declare only the ones the test needs, so that it can run
     * on an organization where the other payment providers are not configured.
     */
    protected abstract EnumSet<PaymentProxy> requiredPaymentProxies();

    /**
     * Number of seats of the event
     */
    protected int maxTickets() {
        return 10;
    }

    /**
     * Whether the event created for the test also gets an access-restricted category ("Restricted", 5 seats).
     */
    protected boolean withRestrictedCategory() {
        return false;
    }

    /**
     * The event of the test, with the given URL
     */
    protected AdminConsole.EventDefinition eventDefinition(String slug) {
        return new AdminConsole.EventDefinition(slug,
            "Event Name",
            "Pollegio 6742 Switzerland",
            "text description",
            "https://alf.io",
            "https://alf.io",
            "https://alf.io",
            maxTickets(),
            "10",
            "CHF",
            "7.7",
            true,
            requiredPaymentProxies(),
            CATEGORY_NAME);
    }
}
