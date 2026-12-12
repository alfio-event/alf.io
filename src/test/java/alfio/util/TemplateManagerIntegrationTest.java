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
package alfio.util;

import alfio.TestConfiguration;
import alfio.config.DataSourceConfiguration;
import alfio.config.Initializer;
import alfio.manager.EventManager;
import alfio.manager.UploadedResourceManager;
import alfio.manager.system.ConfigurationManager;
import alfio.manager.user.UserManager;
import alfio.model.Event;
import alfio.model.TicketCategory;
import alfio.model.metadata.AlfioMetadata;
import alfio.model.modification.ConfigurationModification;
import alfio.model.modification.DateTimeModification;
import alfio.model.modification.TicketCategoryModification;
import alfio.model.modification.UploadBase64FileModification;
import alfio.model.system.ConfigurationKeys;
import alfio.repository.EventRepository;
import alfio.repository.system.ConfigurationRepository;
import alfio.repository.user.OrganizationRepository;
import alfio.test.util.AlfioIntegrationTest;
import alfio.test.util.IntegrationTestUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import static alfio.test.util.IntegrationTestUtil.DESCRIPTION;
import static alfio.test.util.IntegrationTestUtil.initEvent;
import static alfio.test.util.IntegrationTestUtil.owner;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Which overrides {@link TemplateManager#renderTemplate} uses for a multipart e-mail, and how it renders them.
 */
@AlfioIntegrationTest
@ContextConfiguration(classes = {DataSourceConfiguration.class, TestConfiguration.class})
@ActiveProfiles({Initializer.PROFILE_DEV, Initializer.PROFILE_DISABLE_JOBS, Initializer.PROFILE_INTEGRATION_TEST})
class TemplateManagerIntegrationTest extends BaseIntegrationTest {

    private static final TemplateResource TEMPLATE = TemplateResource.TICKET_EMAIL;
    private static final String MJML = """
        <mjml>
          <mj-body>
            <mj-section>
              <mj-column>
                <mj-text>HTML-OVERRIDE {{event.displayName}}</mj-text>
                <mj-button href="{{ticketUrl}}">Open the ticket</mj-button>
              </mj-column>
            </mj-section>
          </mj-body>
        </mjml>
        """;

    @Autowired
    private TemplateManager templateManager;
    @Autowired
    private UploadedResourceManager uploadedResourceManager;
    @Autowired
    private ConfigurationRepository configurationRepository;
    @Autowired
    private ConfigurationManager configurationManager;
    @Autowired
    private OrganizationRepository organizationRepository;
    @Autowired
    private UserManager userManager;
    @Autowired
    private EventManager eventManager;
    @Autowired
    private EventRepository eventRepository;

    private Event event;
    private String username;
    private Map<String, Object> model;

    @BeforeEach
    void setUp() {
        IntegrationTestUtil.ensureMinimalConfiguration(configurationRepository);
        var categories = List.of(
            new TicketCategoryModification(null, "default", TicketCategory.TicketAccessType.INHERIT, 10,
                new DateTimeModification(LocalDate.now(ClockProvider.clock()).minusDays(1), LocalTime.now(ClockProvider.clock())),
                new DateTimeModification(LocalDate.now(ClockProvider.clock()).plusDays(1), LocalTime.now(ClockProvider.clock())),
                DESCRIPTION, BigDecimal.TEN, false, "", false, null, null, null, null, null, 0, null, null, AlfioMetadata.empty()));
        var pair = initEvent(categories, organizationRepository, userManager, eventManager, eventRepository);
        event = pair.getLeft();
        username = pair.getRight();
        var organization = organizationRepository.getById(event.getOrganizationId());
        model = TEMPLATE.prepareSampleModel(organization, event, Optional.empty());
    }

    @Test
    void withoutOverridesTheDefaultTemplatesAreUsed() {
        var rendered = render();
        assertTrue(rendered.isMultipart());
        assertFalse(rendered.getHtmlPart().contains("HTML-OVERRIDE"));
        assertTrue(rendered.getTextPart().contains(event.getDisplayName()));
    }

    @Test
    void aTextOverrideIsSentAsPlainText() {
        saveForEvent(TEMPLATE.getSavedName(Locale.ENGLISH), "TEXT-OVERRIDE {{event.displayName}}");
        var rendered = render();
        assertFalse(rendered.isMultipart());
        assertEquals("TEXT-OVERRIDE " + event.getDisplayName(), rendered.getTextPart());
    }

    @Test
    void anHtmlOverrideIsSentAsMultipartWithAGeneratedTextPart() {
        saveForEvent(TEMPLATE.getSavedHtmlName(Locale.ENGLISH), templateManager.compileMjml(MJML, Locale.ENGLISH));
        var rendered = render();
        assertTrue(rendered.isMultipart());
        assertTrue(rendered.getHtmlPart().contains("HTML-OVERRIDE " + event.getDisplayName()));
        assertTrue(rendered.getHtmlPart().contains("lang=\"en\""));
        var text = rendered.getTextPart();
        assertTrue(text.contains("HTML-OVERRIDE " + event.getDisplayName()), text);
        assertTrue(text.contains("Open the ticket (" + model.get("ticketUrl") + ")"), text);
        assertFalse(text.contains("<"), text);
    }

    @Test
    void theTextVersionLeavesOutTheWalletLinks() {
        var mjml = """
            <mjml>
              <mj-body>
                <mj-section>
                  <mj-column>
                    <mj-text>WALLETS</mj-text>
                    <mj-image alt="Add to Google Wallet" src="{{baseUrl}}/google.png" href="{{baseUrl}}/api/wallet/event/{{event.shortName}}/v1/version/passes/{{ticket.publicUuid}}" />
                    <mj-image alt="Add to Apple Wallet" src="{{baseUrl}}/apple.png" href="{{baseUrl}}/api/pass/event/{{event.shortName}}/v1/version/passes/{{ticket.publicUuid}}" />
                  </mj-column>
                </mj-section>
              </mj-body>
            </mjml>
            """;
        saveForEvent(TEMPLATE.getSavedHtmlName(Locale.ENGLISH), templateManager.compileMjml(mjml, Locale.ENGLISH));
        var rendered = render();
        assertTrue(rendered.getHtmlPart().contains("/api/wallet/event/" + event.getShortName()));
        assertTrue(rendered.getHtmlPart().contains("/api/pass/event/" + event.getShortName()));
        var text = rendered.getTextPart();
        assertTrue(text.contains("WALLETS"), text);
        assertFalse(text.contains("Wallet"), text);
        assertFalse(text.contains("/api/wallet/"), text);
        assertFalse(text.contains("/api/pass/"), text);
    }

    @Test
    void theHtmlOverrideWinsOverTheTextOverrideWhateverTheirLevel() {
        // the text override is more specific (event) than the HTML override (organization)
        saveForEvent(TEMPLATE.getSavedName(Locale.ENGLISH), "TEXT-OVERRIDE");
        uploadedResourceManager.saveResource(event.getOrganizationId(), file(TEMPLATE.getSavedHtmlName(Locale.ENGLISH), templateManager.compileMjml(MJML, Locale.ENGLISH)));
        var rendered = render();
        assertTrue(rendered.isMultipart());
        assertTrue(rendered.getHtmlPart().contains("HTML-OVERRIDE"));
        assertFalse(rendered.getTextPart().contains("TEXT-OVERRIDE"));
    }

    @Test
    void theHtmlOverrideOfAnotherLanguageIsIgnored() {
        saveForEvent(TEMPLATE.getSavedHtmlName(Locale.GERMAN), templateManager.compileMjml(MJML, Locale.GERMAN));
        assertFalse(render().getHtmlPart().contains("HTML-OVERRIDE"));
    }

    @Test
    void withHtmlEmailsDisabledTheGeneratedTextIsSentAsPlainText() {
        configurationManager.saveAllEventConfiguration(event.getId(), event.getOrganizationId(),
            List.of(new ConfigurationModification(null, ConfigurationKeys.ENABLE_HTML_EMAILS.name(), "false")), owner(username));
        saveForEvent(TEMPLATE.getSavedHtmlName(Locale.ENGLISH), templateManager.compileMjml(MJML, Locale.ENGLISH));
        var rendered = render();
        assertFalse(rendered.isMultipart());
        assertTrue(rendered.getTextPart().contains("HTML-OVERRIDE " + event.getDisplayName()));
    }

    @Test
    void anHtmlOverrideThatCannotBeRenderedFailsTheEmail() {
        // saved without the checks of the editor: an unclosed section
        saveForEvent(TEMPLATE.getSavedHtmlName(Locale.ENGLISH), "<p>{{#event}}unclosed</p>");
        assertThrows(IllegalStateException.class, this::render);
    }

    @Test
    void invalidMjmlIsRejected() {
        var noRoot = assertThrows(TemplateManager.InvalidTemplateException.class, () -> templateManager.compileMjml("<p>no mjml</p>", Locale.ENGLISH));
        assertTrue(noRoot.getMessage().startsWith("Invalid MJML"), noRoot.getMessage());
        var unclosedSection = "<mjml><mj-body><mj-section><mj-column><mj-text>{{#event}}</mj-text></mj-column></mj-section></mj-body></mjml>";
        assertThrows(TemplateManager.InvalidTemplateException.class, () -> templateManager.compileMjml(unclosedSection, Locale.ENGLISH));
    }

    @Test
    void mjIncludeIsIgnored() {
        var mjml = "<mjml><mj-body><mj-include path=\"/etc/hostname\" /><mj-section><mj-column><mj-text>content</mj-text></mj-column></mj-section></mj-body></mjml>";
        var html = templateManager.compileMjml(mjml, Locale.ENGLISH);
        assertTrue(html.contains("content"));
    }

    @Test
    void theDefaultMjmlSourcesExist() {
        for (var resource : TemplateResource.values()) {
            if (resource.isMultipart()) {
                assertNotNull(getClass().getResource(resource.mjmlClassPath()), resource.mjmlClassPath());
            } else {
                assertNull(resource.mjmlClassPath());
            }
        }
    }

    @Test
    void theDefaultMjmlSourcesPassTheChecks() throws Exception {
        for (var resource : TemplateResource.values()) {
            if (resource.isMultipart()) {
                try (var in = getClass().getResourceAsStream(resource.mjmlClassPath())) {
                    var mjml = new String(Objects.requireNonNull(in).readAllBytes(), StandardCharsets.UTF_8);
                    assertDoesNotThrow(() -> templateManager.compileMjml(mjml, Locale.ENGLISH), resource.name());
                }
            }
        }
    }

    @Test
    void unsafeContentIsRejected() {
        var mjml = "<mjml><mj-body><mj-raw><script>alert(1)</script></mj-raw>"
            + "<mj-section><mj-column><mj-button href=\"javascript:alert(2)\">Click</mj-button></mj-column></mj-section></mj-body></mjml>";
        var e = assertThrows(TemplateManager.InvalidTemplateException.class, () -> templateManager.compileMjml(mjml, Locale.ENGLISH));
        assertTrue(e.getMessage().contains("<script>"), e.getMessage());
        assertTrue(e.getMessage().contains("javascript:"), e.getMessage());
    }

    private RenderedTemplate render() {
        return templateManager.renderTemplate(event, TEMPLATE, model, Locale.ENGLISH);
    }

    private void saveForEvent(String name, String content) {
        uploadedResourceManager.saveResource(event.getOrganizationId(), event.getId(), file(name, content));
    }

    private static UploadBase64FileModification file(String name, String content) {
        var file = new UploadBase64FileModification();
        file.setName(name);
        file.setFileAsString(content);
        file.setType("text/plain");
        return file;
    }
}
