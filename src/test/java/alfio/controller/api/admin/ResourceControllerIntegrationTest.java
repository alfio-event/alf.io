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

import alfio.TestConfiguration;
import alfio.config.DataSourceConfiguration;
import alfio.config.Initializer;
import alfio.controller.api.ControllerConfiguration;
import alfio.manager.EventManager;
import alfio.manager.UploadedResourceManager;
import alfio.manager.support.AccessDeniedException;
import alfio.manager.user.UserManager;
import alfio.model.Event;
import alfio.model.TicketCategory;
import alfio.model.metadata.AlfioMetadata;
import alfio.model.modification.DateTimeModification;
import alfio.model.modification.TicketCategoryModification;
import alfio.model.modification.UploadBase64FileModification;
import alfio.repository.EventRepository;
import alfio.repository.system.ConfigurationRepository;
import alfio.repository.user.OrganizationRepository;
import alfio.test.util.AlfioIntegrationTest;
import alfio.test.util.IntegrationTestUtil;
import alfio.util.ClockProvider;
import alfio.util.TemplateManager;
import alfio.util.TemplateResource;
import org.apache.commons.lang3.tuple.Pair;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;

import static alfio.test.util.IntegrationTestUtil.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The endpoints of the HTML overrides of the multipart e-mail templates: default MJML, preview, save and delete.
 */
@AlfioIntegrationTest
@ContextConfiguration(classes = {DataSourceConfiguration.class, TestConfiguration.class, ControllerConfiguration.class})
@ActiveProfiles({Initializer.PROFILE_DEV, Initializer.PROFILE_DISABLE_JOBS, Initializer.PROFILE_INTEGRATION_TEST})
class ResourceControllerIntegrationTest {

    private static final TemplateResource TEMPLATE = TemplateResource.TICKET_EMAIL;
    private static final String LOCALE = "en";
    private static final String MJML = """
        <mjml>
          <mj-body>
            <mj-section>
              <mj-column>
                <mj-text>PREVIEW-MARKER {{event.displayName}}</mj-text>
                <mj-button href="{{ticketUrl}}">Open the ticket</mj-button>
              </mj-column>
            </mj-section>
          </mj-body>
        </mjml>
        """;

    @Autowired
    private ResourceController controller;
    @Autowired
    private UploadedResourceManager uploadedResourceManager;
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

    private Event event;
    private Principal owner;

    @BeforeEach
    void setUp() {
        IntegrationTestUtil.ensureMinimalConfiguration(configurationRepository);
        var eventAndUser = createEvent();
        event = eventAndUser.getLeft();
        owner = principal(owner(eventAndUser.getRight()));
    }

    @Test
    void theDefaultMjmlIsTranslated() throws Exception {
        var response = new MockHttpServletResponse();
        controller.getMjmlTemplate(TEMPLATE, LOCALE, response);
        var mjml = response.getContentAsString(StandardCharsets.UTF_8);
        assertTrue(mjml.contains("<mjml>"), mjml);
        assertTrue(mjml.contains("You're in!"), mjml);
        assertFalse(mjml.contains("{{#i18n}}"), mjml);
    }

    @Test
    void aTextTemplateHasNoMjml() throws Exception {
        var response = new MockHttpServletResponse();
        controller.getMjmlTemplate(TemplateResource.REMINDER_EMAIL, LOCALE, response);
        assertEquals(404, response.getStatus());
    }

    @Test
    void previewReturnsTheHtmlAndTheGeneratedText() {
        var preview = controller.previewHtmlTemplate(TEMPLATE, LOCALE, event.getOrganizationId(), event.getId(), null, upload(MJML), owner);
        assertTrue(preview.html().contains("PREVIEW-MARKER " + event.getDisplayName()));
        assertTrue(preview.text().contains("PREVIEW-MARKER " + event.getDisplayName()), preview.text());
        assertTrue(preview.text().contains("Open the ticket (http://your-domain.tld/ticket-url)"), preview.text());
        assertTrue(preview.htmlEnabled());
    }

    @Test
    void previewImagesAreServedByThisInstance() {
        var mjml = "<mjml><mj-body><mj-section><mj-column><mj-image src=\"{{baseUrl}}/resources/images/email/icon_map.png\" /></mj-column></mj-section></mj-body></mjml>";
        var preview = controller.previewHtmlTemplate(TEMPLATE, LOCALE, event.getOrganizationId(), event.getId(), null, upload(mjml), owner);
        assertTrue(preview.html().contains(IntegrationTestUtil.BASE_URL + "/resources/images/email/icon_map.png"), preview.html());
    }

    @Test
    void previewOfInvalidMjmlReportsTheError() {
        var upload = upload("<p>not mjml</p>");
        var error = assertThrows(TemplateManager.InvalidTemplateException.class,
            () -> controller.previewHtmlTemplate(TEMPLATE, LOCALE, event.getOrganizationId(), event.getId(), null, upload, owner));
        assertTrue(controller.handleSyntaxError(error).startsWith("Invalid MJML"));
    }

    @Test
    void saveWritesTheSourceAndTheCompiledTemplate() {
        controller.saveHtmlOverride(TEMPLATE, LOCALE, event.getOrganizationId(), event.getId(), upload(MJML), owner);
        var locale = Locale.ENGLISH;
        assertEquals(MJML, content(TEMPLATE.getSavedMjmlName(locale)));
        var compiled = content(TEMPLATE.getSavedHtmlName(locale));
        assertTrue(compiled.contains("<html"), compiled);
        assertTrue(compiled.contains("PREVIEW-MARKER {{event.displayName}}"), compiled);
        assertFalse(uploadedResourceManager.hasResource(event.getOrganizationId(), TEMPLATE.getSavedHtmlName(locale)), "saved for the event only");

        controller.deleteHtmlOverride(TEMPLATE, LOCALE, event.getOrganizationId(), event.getId(), owner);
        assertFalse(uploadedResourceManager.hasResource(event.getOrganizationId(), event.getId(), TEMPLATE.getSavedMjmlName(locale)));
        assertFalse(uploadedResourceManager.hasResource(event.getOrganizationId(), event.getId(), TEMPLATE.getSavedHtmlName(locale)));
    }

    @Test
    void saveForTheOrganization() {
        controller.saveHtmlOverride(TEMPLATE, LOCALE, event.getOrganizationId(), null, upload(MJML), owner);
        assertTrue(uploadedResourceManager.hasResource(event.getOrganizationId(), TEMPLATE.getSavedHtmlName(Locale.ENGLISH)));
        assertTrue(uploadedResourceManager.hasResource(event.getOrganizationId(), TEMPLATE.getSavedMjmlName(Locale.ENGLISH)));
    }

    @Test
    void invalidTemplatesAreNotSaved() {
        var noMjml = upload("<p>not mjml</p>");
        assertThrows(TemplateManager.InvalidTemplateException.class,
            () -> controller.saveHtmlOverride(TEMPLATE, LOCALE, event.getOrganizationId(), event.getId(), noMjml, owner));
        var unclosedSection = upload("<mjml><mj-body><mj-section><mj-column><mj-text>{{#event}}</mj-text></mj-column></mj-section></mj-body></mjml>");
        assertThrows(TemplateManager.InvalidTemplateException.class,
            () -> controller.saveHtmlOverride(TEMPLATE, LOCALE, event.getOrganizationId(), event.getId(), unclosedSection, owner));
        assertFalse(uploadedResourceManager.hasResource(event.getOrganizationId(), event.getId(), TEMPLATE.getSavedMjmlName(Locale.ENGLISH)));
        assertFalse(uploadedResourceManager.hasResource(event.getOrganizationId(), event.getId(), TEMPLATE.getSavedHtmlName(Locale.ENGLISH)));
    }

    @Test
    void textTemplatesHaveNoHtmlOverride() {
        var upload = upload(MJML);
        assertThrows(IllegalArgumentException.class,
            () -> controller.saveHtmlOverride(TemplateResource.REMINDER_EMAIL, LOCALE, event.getOrganizationId(), event.getId(), upload, owner));
    }

    @Test
    void onlyTheOwnersCanSaveAndPreview() {
        var otherOwner = principal(owner(createEvent().getRight()));
        var upload = upload(MJML);
        int organizationId = event.getOrganizationId();
        int eventId = event.getId();
        assertThrows(AccessDeniedException.class, () -> controller.saveHtmlOverride(TEMPLATE, LOCALE, organizationId, eventId, upload, otherOwner));
        assertThrows(AccessDeniedException.class, () -> controller.saveHtmlOverride(TEMPLATE, LOCALE, organizationId, null, upload, otherOwner));
        assertThrows(AccessDeniedException.class, () -> controller.deleteHtmlOverride(TEMPLATE, LOCALE, organizationId, eventId, otherOwner));
        assertThrows(AccessDeniedException.class, () -> controller.previewHtmlTemplate(TEMPLATE, LOCALE, organizationId, eventId, null, upload, otherOwner));
        // the system templates are reserved to the administrators
        assertThrows(AccessDeniedException.class, () -> controller.saveHtmlOverride(TEMPLATE, LOCALE, null, null, upload, owner));
        assertThrows(AccessDeniedException.class, () -> controller.deleteHtmlOverride(TEMPLATE, LOCALE, null, null, owner));
        assertFalse(uploadedResourceManager.hasResource(TEMPLATE.getSavedHtmlName(Locale.ENGLISH)));
    }

    @Test
    void theOverridesAreFoundAsWhenSending() {
        var locale = Locale.ENGLISH;
        int organizationId = event.getOrganizationId();
        int eventId = event.getId();
        var none = controller.getOverrides(TEMPLATE, LOCALE, organizationId, eventId, owner);
        assertNull(none.html());
        assertNull(none.text());

        // an HTML override of the system, which the organizer cannot read as a resource, and a text override of the event
        var systemFiles = List.of(TEMPLATE.getSavedHtmlName(locale), TEMPLATE.getSavedMjmlName(locale));
        uploadedResourceManager.saveResources(null, null, List.of(named(systemFiles.get(0), "<p>compiled</p>"), named(systemFiles.get(1), MJML)));
        uploadedResourceManager.saveResource(organizationId, eventId, named(TEMPLATE.getSavedName(locale), "text version"));
        try {
            var inherited = controller.getOverrides(TEMPLATE, LOCALE, organizationId, eventId, owner);
            assertEquals(MJML, inherited.html().content(), "the MJML source, not the compiled template");
            assertNull(inherited.html().metadata().getOrganizationId(), "inherited from the system");
            assertEquals("text version", inherited.text().content());
            assertEquals(eventId, inherited.text().metadata().getEventId());

            controller.saveHtmlOverride(TEMPLATE, LOCALE, organizationId, null, upload(MJML.replace("PREVIEW-MARKER", "ORGANIZATION")), owner);
            var organization = controller.getOverrides(TEMPLATE, LOCALE, organizationId, eventId, owner);
            assertTrue(organization.html().content().contains("ORGANIZATION"));
            assertEquals(organizationId, organization.html().metadata().getOrganizationId());
            assertNull(organization.html().metadata().getEventId());
        } finally {
            uploadedResourceManager.deleteResources(null, null, systemFiles);
        }
    }

    @Test
    void anOverrideWithoutItsSourceIsNotReturned() {
        int organizationId = event.getOrganizationId();
        int eventId = event.getId();
        // e.g. the source was deleted after the compiled template was found
        uploadedResourceManager.saveResource(organizationId, eventId, named(TEMPLATE.getSavedHtmlName(Locale.ENGLISH), "<p>compiled</p>"));
        assertNull(controller.getOverrides(TEMPLATE, LOCALE, organizationId, eventId, owner).html());
    }

    @Test
    void theOverridesAreReservedToTheOwners() {
        var otherOwner = principal(owner(createEvent().getRight()));
        int organizationId = event.getOrganizationId();
        int eventId = event.getId();
        assertThrows(AccessDeniedException.class, () -> controller.getOverrides(TEMPLATE, LOCALE, organizationId, eventId, otherOwner));
        assertThrows(AccessDeniedException.class, () -> controller.getOverrides(TEMPLATE, LOCALE, organizationId, null, otherOwner));
        assertThrows(AccessDeniedException.class, () -> controller.getOverrides(TEMPLATE, LOCALE, null, null, owner));
    }

    @Test
    void unsafeTemplatesAreNotSaved() {
        var unsafe = upload(MJML.replace("PREVIEW-MARKER", "<a href=\"javascript:alert(1)\">click</a>"));
        var e = assertThrows(TemplateManager.InvalidTemplateException.class,
            () -> controller.saveHtmlOverride(TEMPLATE, LOCALE, event.getOrganizationId(), event.getId(), unsafe, owner));
        assertTrue(e.getMessage().contains("javascript:"), e.getMessage());
        assertFalse(uploadedResourceManager.hasResource(event.getOrganizationId(), event.getId(), TEMPLATE.getSavedHtmlName(Locale.ENGLISH)));
    }

    @Test
    void theHtmlOverrideCannotBeUploadedAsAResource() {
        int organizationId = event.getOrganizationId();
        int eventId = event.getId();
        var compiled = named(TEMPLATE.getSavedHtmlName(Locale.ENGLISH), "<script>alert(1)</script>");
        var source = named(TEMPLATE.getSavedMjmlName(Locale.ENGLISH), MJML);
        assertThrows(IllegalArgumentException.class, () -> controller.uploadFile(organizationId, eventId, compiled, owner));
        assertThrows(IllegalArgumentException.class, () -> controller.uploadFile(organizationId, source, owner));
        assertFalse(uploadedResourceManager.hasResource(organizationId, eventId, compiled.getName()));
        // the text override is still saved as a resource
        controller.uploadFile(organizationId, eventId, named(TEMPLATE.getSavedName(Locale.ENGLISH), "text"), owner);
        assertTrue(uploadedResourceManager.hasResource(organizationId, eventId, TEMPLATE.getSavedName(Locale.ENGLISH)));
    }

    private Pair<Event, String> createEvent() {
        var categories = List.of(
            new TicketCategoryModification(null, "default", TicketCategory.TicketAccessType.INHERIT, 10,
                new DateTimeModification(LocalDate.now(ClockProvider.clock()).minusDays(1), LocalTime.now(ClockProvider.clock())),
                new DateTimeModification(LocalDate.now(ClockProvider.clock()).plusDays(1), LocalTime.now(ClockProvider.clock())),
                DESCRIPTION, BigDecimal.TEN, false, "", false, null, null, null, null, null, 0, null, null, AlfioMetadata.empty()));
        return initEvent(categories, organizationRepository, userManager, eventManager, eventRepository);
    }

    private String content(String name) {
        var out = new ByteArrayOutputStream();
        uploadedResourceManager.outputResource(event.getOrganizationId(), event.getId(), name, out);
        return out.toString(StandardCharsets.UTF_8);
    }

    private static UploadBase64FileModification named(String name, String content) {
        var upload = upload(content);
        upload.setName(name);
        return upload;
    }

    private static UploadBase64FileModification upload(String content) {
        var upload = new UploadBase64FileModification();
        upload.setFileAsString(content);
        upload.setType("text/plain");
        return upload;
    }
}
