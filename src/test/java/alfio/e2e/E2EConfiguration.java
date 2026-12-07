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

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxOptions;
import org.openqa.selenium.remote.DesiredCapabilities;
import org.openqa.selenium.remote.LocalFileDetector;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.Map;

import static java.util.Map.entry;

@Configuration(proxyBeanMethods = false)
class E2EConfiguration {

    private static final Logger LOGGER = LoggerFactory.getLogger(E2EConfiguration.class);
    private static final int WINDOW_WIDTH = 1920;
    private static final int WINDOW_HEIGHT = 1080;

    private static WebDriver buildRemoteDriver(URL url,
                                               String os,
                                               String osVersion,
                                               String browser,
                                               String browserVersion,
                                               String profileName,
                                               String sessionName) {
        DesiredCapabilities caps = new DesiredCapabilities();
        caps.setCapability("browserName", browser);
        caps.setCapability("bstack:options", Map.ofEntries(
            entry("os", os),
            entry("osVersion", osVersion),
            entry("browserVersion", browserVersion),
            entry("buildName", profileName),
            entry("sessionName", sessionName),
            entry("consoleLogs", "errors"),
            entry("networkLogs", "true"),
            entry("seleniumVersion", "4.16.1"),
            entry("idleTimeout", "180")
        ));
        var driver = new RemoteWebDriver(url, caps);
        // upload local files to the remote browser. Must be set before looking up elements, since they copy the detector
        driver.setFileDetector(new LocalFileDetector());
        return driver;
    }

    private static String browserStackUrl(Environment env) {
        return "https://"
            + env.getRequiredProperty("browserstack.username")
            + ":"
            + env.getRequiredProperty("browserstack.access.key")
            + "@hub-cloud.browserstack.com/wd/hub";
    }

    private static BrowserWebDriver build(String browser, URL url, String githubBuildNumber, String sessionName) {
        return switch (browser) {
            case "chrome" ->
                    new BrowserWebDriver(BrowserWebDriver.Browser.CHROME, buildRemoteDriver(url, "Windows", "10", "Chrome", "latest", "testFlowChrome" + githubBuildNumber, sessionName));
            case "firefox" ->
                    new BrowserWebDriver(BrowserWebDriver.Browser.FIREFOX, buildRemoteDriver(url, "Windows", "10", "Firefox", "latest", "testFlowFirefox" + githubBuildNumber, sessionName));
            case "safari" ->
                    new BrowserWebDriver(BrowserWebDriver.Browser.SAFARI, buildRemoteDriver(url, "OS X", "Big Sur", "Safari", "14.1", "testFlowSafari" + githubBuildNumber, sessionName));
            default -> throw new IllegalStateException("unknown browser" + browser);
        };
    }

    @Bean
    BrowserWebDriver.Factory browserWebDriverFactory(Environment env) throws MalformedURLException {
        if(BaseE2ETest.CI_RUN) {
            var browser = env.getRequiredProperty("e2e.browser");
            LOGGER.info("e2e profile detected, CI profile detected. Running full suite on BrowserStack");
            var url = new URL(browserStackUrl(env));
            var githubBuildNumber = "-" + env.getProperty("github.run.number", "NA");
            return sessionName -> build(browser, url, githubBuildNumber, sessionName);
        } else {
            // the window width can be reduced to reproduce the layout of the BrowserStack browsers (~930px wide)
            int width = env.getProperty("e2e.window.width", Integer.class, WINDOW_WIDTH);
            return switch (env.getProperty("e2e.browser", "chrome")) {
                case "chrome" -> localChrome(width);
                case "firefox" -> localFirefox(width, env.getProperty("e2e.firefox.binary"));
                default -> throw new IllegalStateException("unsupported local browser " + env.getProperty("e2e.browser"));
            };
        }
    }

    /**
     * A real, windowed Chrome, like the browsers CI drives on BrowserStack. Headless Chrome has a different
     * viewport, timing and rendering, so it passes tests that fail in CI.
     * <p>
     * On a desktop, the compositor stops drawing a covered window and its animations freeze, so the dialogs
     * never become usable: run the tests on a virtual display with e2e-test.sh.
     */
    private static BrowserWebDriver.Factory localChrome(int width) {
        LOGGER.info("e2e profile detected, outside of CI. Using local ChromeDriver, window width {}", width);
        var options = new ChromeOptions();
        options.addArguments(
            // a fixed size, so that the layout does not depend on the screen the tests run on
            "--window-size=" + width + "," + WINDOW_HEIGHT,
            // Chrome throttles the timers and the animations of the windows it believes hidden
            "--disable-backgrounding-occluded-windows",
            "--disable-renderer-backgrounding",
            "--disable-background-timer-throttling",
            // the admin follows the browser's language: the tests look for the English texts
            "--lang=en"
        );
        options.setExperimentalOption("prefs", Map.of("intl.accept_languages", "en"));
        return _ -> new BrowserWebDriver(BrowserWebDriver.Browser.CHROME, new ChromeDriver(options));
    }

    /**
     * A real, windowed Firefox, with the same window size and language as {@link #localChrome(int)}.
     */
    private static BrowserWebDriver.Factory localFirefox(int width, String binary) {
        LOGGER.info("e2e profile detected, outside of CI. Using local GeckoDriver, window width {}", width);
        var options = new FirefoxOptions();
        // e.g. the snap's real binary, /snap/firefox/current/usr/lib/firefox/firefox: /usr/bin/firefox is a wrapper script
        if (binary != null) {
            options.setBinary(binary);
        }
        // the admin follows the browser's language: the tests look for the English texts
        options.addPreference("intl.accept_languages", "en");
        options.addPreference("intl.locale.requested", "en-US");
        return _ -> {
            var driver = new FirefoxDriver(options);
            driver.manage().window().setSize(new Dimension(width, WINDOW_HEIGHT));
            return new BrowserWebDriver(BrowserWebDriver.Browser.FIREFOX, driver);
        };
    }
}
