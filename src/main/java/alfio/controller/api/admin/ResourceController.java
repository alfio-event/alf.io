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

import alfio.controller.support.TemplateProcessor;
import alfio.manager.*;
import alfio.manager.i18n.MessageSourceManager;
import alfio.manager.system.ConfigurationManager;
import alfio.model.*;
import alfio.model.modification.UploadBase64FileModification;
import alfio.model.subscription.SubscriptionDescriptor;
import alfio.model.system.ConfigurationKeys;
import alfio.model.transaction.PaymentProxy;
import alfio.model.user.Organization;
import alfio.repository.EventRepository;
import alfio.repository.user.OrganizationRepository;
import alfio.util.ClockProvider;
import alfio.util.LocaleUtil;
import alfio.util.TemplateManager;
import alfio.util.TemplateResource;
import com.samskivert.mustache.MustacheException;
import jakarta.servlet.http.HttpServletResponse;
import lombok.AllArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StreamUtils;
import org.springframework.web.bind.annotation.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Stream;

@RestController
@RequestMapping("/admin/api")
@AllArgsConstructor
public class ResourceController {

    private static final Logger log = LoggerFactory.getLogger(ResourceController.class);
    private static final String TIMEZONE = "Europe/Zurich";
    private final UploadedResourceManager uploadedResourceManager;
    private final EventRepository eventRepository;
    private final MessageSourceManager messageSourceManager;
    private final TemplateManager templateManager;
    private final OrganizationRepository organizationRepository;
    private final FileUploadManager fileUploadManager;
    private final ExtensionManager extensionManager;
    private final ClockProvider clockProvider;
    private final SubscriptionManager subscriptionManager;
    private final AccessService accessService;
    private final ConfigurationManager configurationManager;


    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String handleSyntaxError(Exception ex) {
        log.warn("Exception in resource controller", ex);
        if (ex instanceof TemplateManager.InvalidTemplateException) {
            return ex.getMessage();
        }
        Optional<String> cause = Optional.ofNullable(ex.getCause())
            .filter(e -> e instanceof MustacheException || e instanceof TemplateProcessor.TemplateAccessException)
            .map(Throwable::getMessage);
        return cause.orElse("Something went wrong. Please check the syntax and retry");
    }

    @GetMapping("/overridable-template")
    public List<TemplateResource.Descriptor> getOverridableTemplates() {
        return Stream.of(TemplateResource.values()).filter(TemplateResource::overridable).map(TemplateResource.Descriptor::new).toList();
    }

    @GetMapping("/overridable-template/{name}/{locale}")
    public void getTemplate(@PathVariable TemplateResource name, @PathVariable String locale, HttpServletResponse response) throws IOException {
        writeTranslatedTemplate(name.classPath(), locale, response);
    }

    /**
     * The default MJML source of the HTML version of a multipart template, translated in the given locale:
     * the starting point of an HTML override.
     */
    @GetMapping("/overridable-template/{name}/{locale}/mjml")
    public void getMjmlTemplate(@PathVariable TemplateResource name, @PathVariable String locale, HttpServletResponse response) throws IOException {
        if (!name.isMultipart()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        writeTranslatedTemplate(name.mjmlClassPath(), locale, response);
    }

    private void writeTranslatedTemplate(String classPath, String locale, HttpServletResponse response) throws IOException {
        ByteArrayOutputStream os = new ByteArrayOutputStream();
        try (InputStream is = new ClassPathResource(classPath).getInputStream()) {
            is.transferTo(os);
        }
        Locale loc = LocaleUtil.forLanguageTag(locale);
        String template = os.toString(StandardCharsets.UTF_8);

        response.setContentType(MediaType.TEXT_PLAIN_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().print(TemplateManager.translate(template, loc, messageSourceManager.getRootMessageSource()));
    }

    /**
     * Saves the HTML override of a multipart template: the MJML source, for the editor, and the HTML Mustache template
     * compiled from it, which is used to send the e-mails. Without organizationId the override is saved for the system,
     * without eventId for the organization.
     */
    /**
     * An override of a template, as the editor shows it: the metadata says the scope it was saved in
     */
    public record TemplateOverride(UploadedResource metadata, String content) {
    }

    /**
     * The overrides that are used when sending from the given scope, found with the same cascade
     * (event, organization, system).
     *
     * @param html the HTML override of a multipart template, with its MJML source; null if there is none
     * @param text the text override; null if there is none
     */
    public record TemplateOverrides(TemplateOverride html, TemplateOverride text) {
    }

    /**
     * The overrides of a template that are used when sending from the given scope. An organizer cannot read
     * the resources of the system scope, but they see the system overrides that apply to their e-mails here.
     */
    @GetMapping("/overridable-template/{name}/{locale}/overrides")
    public TemplateOverrides getOverrides(@PathVariable TemplateResource name, @PathVariable String locale,
                                          @RequestParam(required = false, value = "organizationId") Integer organizationId,
                                          @RequestParam(required = false, value = "eventId") Integer eventId,
                                          Principal principal) {
        checkScopeAccess(organizationId, eventId, principal);
        Locale loc = LocaleUtil.forLanguageTag(locale);
        var text = uploadedResourceManager.findCascadingMetadata(organizationId, eventId, name.getSavedName(loc))
            .flatMap(metadata -> overrideOf(metadata, metadata.getName()))
            .orElse(null);
        TemplateOverride html = null;
        if (name.isMultipart()) {
            // sending reads the compiled template: its MJML source is in the same scope
            html = uploadedResourceManager.findCascadingMetadata(organizationId, eventId, name.getSavedHtmlName(loc))
                .flatMap(compiled -> overrideOf(compiled, name.getSavedMjmlName(loc)))
                .orElse(null);
        }
        return new TemplateOverrides(html, text);
    }

    /**
     * The override found in the scope of the given metadata. Empty if its content is gone, e.g. deleted after
     * the metadata was read: the editor then starts from the default, as if the override had never existed.
     */
    private Optional<TemplateOverride> overrideOf(UploadedResource scope, String resourceName) {
        return uploadedResourceManager.findContent(scope.getOrganizationId(), scope.getEventId(), resourceName)
            .map(content -> new TemplateOverride(scope, new String(content, StandardCharsets.UTF_8)));
    }

    @PostMapping("/overridable-template/{name}/{locale}/html-override")
    public void saveHtmlOverride(@PathVariable TemplateResource name, @PathVariable String locale,
                                 @RequestParam(required = false, value = "organizationId") Integer organizationId,
                                 @RequestParam(required = false, value = "eventId") Integer eventId,
                                 @RequestBody UploadBase64FileModification template,
                                 Principal principal) {
        checkScopeAccess(organizationId, eventId, principal);
        requireMultipart(name);
        Locale loc = LocaleUtil.forLanguageTag(locale);
        String mjml = new String(template.getFile(), StandardCharsets.UTF_8);
        String html = templateManager.compileMjml(mjml, loc);
        uploadedResourceManager.saveResources(organizationId, eventId, List.of(
            textResource(name.getSavedHtmlName(loc), html, MediaType.TEXT_HTML_VALUE),
            textResource(name.getSavedMjmlName(loc), mjml, MediaType.TEXT_PLAIN_VALUE)
        ));
    }

    /**
     * Deletes the HTML override of a multipart template: both the MJML source and the compiled template
     */
    @DeleteMapping("/overridable-template/{name}/{locale}/html-override")
    public void deleteHtmlOverride(@PathVariable TemplateResource name, @PathVariable String locale,
                                   @RequestParam(required = false, value = "organizationId") Integer organizationId,
                                   @RequestParam(required = false, value = "eventId") Integer eventId,
                                   Principal principal) {
        checkScopeAccess(organizationId, eventId, principal);
        requireMultipart(name);
        Locale loc = LocaleUtil.forLanguageTag(locale);
        uploadedResourceManager.deleteResources(organizationId, eventId, List.of(name.getSavedHtmlName(loc), name.getSavedMjmlName(loc)));
    }

    /**
     * Compiles the given MJML source and renders it with a sample model.
     * Returns the HTML, the text version generated from it, and whether HTML e-mails are enabled.
     */
    @PostMapping("/overridable-template/{name}/{locale}/preview-html")
    public TemplateManager.HtmlEmail previewHtmlTemplate(@PathVariable TemplateResource name, @PathVariable String locale,
                                                         @RequestParam("organizationId") int organizationId,
                                                         @RequestParam(required = false, value = "eventId") Integer eventId,
                                                         @RequestParam(required = false, value = "subscriptionDescriptorId") UUID subscriptionDescriptorId,
                                                         @RequestBody UploadBase64FileModification template,
                                                         Principal principal) {
        requireMultipart(name);
        Locale loc = LocaleUtil.forLanguageTag(locale);
        var preview = previewContext(name, organizationId, eventId, subscriptionDescriptorId, principal);
        String html = templateManager.compileMjml(new String(template.getFile(), StandardCharsets.UTF_8), loc);
        // the sample model points to a placeholder domain: the images of the e-mail are served by this instance
        Map<String, Object> model = new HashMap<>(preview.model());
        configurationManager.getFor(ConfigurationKeys.BASE_URL, preview.purchaseContext().getConfigurationLevel())
            .getValue()
            .ifPresent(baseUrl -> model.put("baseUrl", StringUtils.removeEnd(baseUrl, "/")));
        return templateManager.renderHtmlEmail(preview.purchaseContext(), html, model, loc);
    }

    private record PreviewContext(PurchaseContext purchaseContext, Map<String, Object> model) {
    }

    /**
     * The purchase context and the sample model of a preview, after checking that the user can access them
     */
    private PreviewContext previewContext(TemplateResource name, int organizationId, Integer eventId, UUID subscriptionDescriptorId, Principal principal) {
        PurchaseContext purchaseContext = getPurchaseContext(organizationId, eventId, subscriptionDescriptorId, principal, name);
        if (eventId != null || subscriptionDescriptorId != null) {
            accessService.checkPurchaseContextOwnership(principal, organizationId, eventId, subscriptionDescriptorId);
        } else {
            accessService.checkOrganizationOwnership(principal, organizationId);
        }
        Organization organization = organizationRepository.getById(organizationId);
        Optional<TemplateResource.ImageData> image = TemplateProcessor.extractImageModel(purchaseContext, fileUploadManager);
        return new PreviewContext(purchaseContext, name.prepareSampleModel(organization, purchaseContext, image));
    }

    /**
     * The HTML override of a template must go through the html-override endpoint, which compiles and checks it
     */
    private static void rejectHtmlOverrideFile(UploadBase64FileModification upload) {
        if (TemplateResource.isHtmlOverrideFile(upload.getName())) {
            throw new IllegalArgumentException("HTML templates must be saved from the template editor");
        }
    }

    private static void requireMultipart(TemplateResource name) {
        if (!name.isMultipart()) {
            throw new IllegalArgumentException(name + " has no HTML version");
        }
    }

    private static UploadBase64FileModification textResource(String fileName, String content, String contentType) {
        var resource = new UploadBase64FileModification();
        resource.setName(fileName);
        resource.setFileAsString(content);
        resource.setType(contentType);
        return resource;
    }

    @PostMapping("/overridable-template/{name}/{locale}/preview")
    public void previewTemplate(@PathVariable TemplateResource name, @PathVariable String locale,
                                @RequestParam(required = false, value = "organizationId") Integer organizationId,
                                @RequestParam(required = false, value = "eventId") Integer eventId,
                                @RequestParam(required = false, value = "subscriptionDescriptorId") UUID subscriptionDescriptorId,
                                @RequestBody UploadBase64FileModification template,
                                Principal principal,
                                HttpServletResponse response) throws IOException {


        Locale loc = LocaleUtil.forLanguageTag(locale);

        if (organizationId != null) {
            var preview = previewContext(name, organizationId, eventId, subscriptionDescriptorId, principal);
            var purchaseContext = preview.purchaseContext();
            String renderedTemplate = templateManager.renderString(purchaseContext, new String(name.replaceTokens(template.getFile())), preview.model(), loc, name.getTemplateOutput());
            if(MediaType.TEXT_PLAIN_VALUE.equals(name.getRenderedContentType()) || TemplateResource.MULTIPART_ALTERNATIVE_MIMETYPE.equals(name.getRenderedContentType())) {
                response.addHeader("Content-Disposition", "attachment; filename="+name.name()+".txt");
                response.setContentType(MediaType.TEXT_PLAIN_VALUE);
                response.setCharacterEncoding("UTF-8");
                try(OutputStream os = response.getOutputStream()) {
                    StreamUtils.copy(renderedTemplate,StandardCharsets.UTF_8, os);
                }
            } else if (MediaType.APPLICATION_PDF_VALUE.equals(name.getRenderedContentType())) {
                try (OutputStream os = response.getOutputStream()) {
                    response.setContentType(MediaType.APPLICATION_PDF_VALUE);
                    response.addHeader("Content-Disposition", "attachment; filename="+name.name()+".pdf");
                    TemplateProcessor.renderToPdf(renderedTemplate, os, extensionManager, purchaseContext, fileUploadManager);
                }
            } else {
                throw new IllegalStateException("cannot enter here!");
            }
        }
    }

    private PurchaseContext getPurchaseContext(int organizationId,
                                               Integer eventId,
                                               UUID subscriptionDescriptorId,
                                               Principal principal,
                                               TemplateResource templateResource) {
        if (templateResource.getPurchaseContextType() == PurchaseContext.PurchaseContextType.event) {
            return getEvent(organizationId, eventId, principal);
        }
        return getSubscriptionDescriptor(organizationId, subscriptionDescriptorId, principal);
    }

    private SubscriptionDescriptor getSubscriptionDescriptor(int organizationId, UUID subscriptionDescriptorId, Principal principal) {
        if (subscriptionDescriptorId != null) {
            return subscriptionManager.getSubscriptionById(subscriptionDescriptorId).orElseThrow();
        }

        Function<String, Map<String, String>> contentProducer = prefix -> ContentLanguage.ALL_LANGUAGES.stream()
            .map(cl -> Map.entry(cl.getLanguage(), cl.getDisplayLanguage() + " " + prefix))
            .reduce(new HashMap<String, String>(), (map, entry) -> {
                map.put(entry.getKey(), entry.getValue());
                return map;
            }, (map1, map2) -> {
                map1.putAll(map2);
                return map1;
            });
        checkAccess(organizationId, principal);
        var zoneId = ZoneId.of(TIMEZONE);
        return new SubscriptionDescriptor(UUID.randomUUID(),
            contentProducer.apply("title"),
            contentProducer.apply("description"),
            -1,
            ZonedDateTime.now(clockProvider.withZone(zoneId)),
            ZonedDateTime.now(clockProvider.withZone(zoneId)),
            ZonedDateTime.now(clockProvider.withZone(zoneId)).plusDays(1),
            100,
            new BigDecimal("7.7"),
            PriceContainer.VatStatus.INCLUDED,
            "CHF",
            true,
            organizationId,
            1,
            SubscriptionDescriptor.SubscriptionValidityType.NOT_SET,
            null,
            -1,
            ZonedDateTime.now(clockProvider.withZone(zoneId)),
            ZonedDateTime.now(clockProvider.withZone(zoneId)).plusDays(1),
            SubscriptionDescriptor.SubscriptionUsageType.ONCE_PER_EVENT,
            "https://alf.io",
            "https://alf.io",
            null,
            List.of(PaymentProxy.STRIPE.name()),
            "42",
            TIMEZONE,
            true
        );
    }

    private Event getEvent(Integer organizationId, Integer eventId, Principal principal) {
        Event event;
        if (eventId != null) {
            checkAccess(organizationId, eventId, principal);
            event = eventRepository.findById(eventId);
        } else {
            checkAccess(organizationId, principal);
            var zoneId = ZoneId.of(TIMEZONE);
            event = new Event(-1, Event.EventFormat.IN_PERSON, "TEST", "TEST", "TEST", "0", "0", ZonedDateTime.now(clockProvider.withZone(zoneId)),
                ZonedDateTime.now(clockProvider.withZone(zoneId)), TIMEZONE, "http://localhost", "http://localhost", null,
                "http://localhost", null, null, "CHF", BigDecimal.TEN, null, "42", organizationId,
                ContentLanguage.ALL_LANGUAGES_IDENTIFIER, 0, PriceContainer.VatStatus.NONE, "1", Event.Status.PUBLIC);
        }
        return event;
    }


    //------------------

    @GetMapping("/resource")
    public List<UploadedResource> findAll(Principal principal) {
        checkAccess(principal);
        return uploadedResourceManager.findAll();
    }

    @GetMapping("/resource-organization/{organizationId}")
    public List<UploadedResource> findAllForOrganization(@PathVariable int organizationId, Principal principal) {
        checkAccess(organizationId, principal);
        return uploadedResourceManager.findAll(organizationId);
    }

    @GetMapping("/resource-event/{organizationId}/{eventId}")
    public List<UploadedResource> findAllForEvent(@PathVariable int organizationId, @PathVariable int eventId, Principal principal) {
        checkAccess(organizationId, eventId, principal);
        return uploadedResourceManager.findAll(organizationId, eventId);
    }


    //------------------

    @GetMapping("/resource/{name}/metadata")
    public ResponseEntity<UploadedResource> getMetadata(@PathVariable String name, Principal principal) {
        checkAccess(principal);
        if (uploadedResourceManager.hasResource(name)) {
            return new ResponseEntity<>(uploadedResourceManager.get(name), HttpStatus.OK);
        } else {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }
    }

    @GetMapping("/resource-organization/{organizationId}/{name}/metadata")
    public ResponseEntity<UploadedResource> getMetadata(@PathVariable int organizationId, @PathVariable String name, Principal principal) {
        checkAccess(organizationId, principal);
        if (uploadedResourceManager.hasResource(organizationId, name)) {
            return new ResponseEntity<>(uploadedResourceManager.get(organizationId, name), HttpStatus.OK);
        } else {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }
    }

    @GetMapping("/resource-event/{organizationId}/{eventId}/{name}/metadata")
    public ResponseEntity<UploadedResource> getMetadata(@PathVariable int organizationId, @PathVariable int eventId, @PathVariable String name, Principal principal) {
        checkAccess(organizationId, eventId, principal);
        if (uploadedResourceManager.hasResource(organizationId, eventId, name)) {
            return new ResponseEntity<>(uploadedResourceManager.get(organizationId, eventId, name), HttpStatus.OK);
        } else {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }
    }

    //------------------

    @PostMapping("/resource")
    public void uploadFile(@RequestBody UploadBase64FileModification upload, Principal principal) {
        checkAccess(principal);
        rejectHtmlOverrideFile(upload);
        uploadedResourceManager.saveResource(upload).orElseThrow(IllegalArgumentException::new);
    }

    @PostMapping("/resource-organization/{organizationId}")
    public void uploadFile(@PathVariable int organizationId, @RequestBody UploadBase64FileModification upload, Principal principal) {
        checkAccess(organizationId, principal);
        rejectHtmlOverrideFile(upload);
        uploadedResourceManager.saveResource(organizationId, upload).orElseThrow(IllegalArgumentException::new);
    }

    @PostMapping("/resource-event/{organizationId}/{eventId}")
    public void uploadFile(@PathVariable int organizationId, @PathVariable int eventId, @RequestBody UploadBase64FileModification upload, Principal principal) {
        checkAccess(organizationId, eventId, principal);
        rejectHtmlOverrideFile(upload);
        uploadedResourceManager.saveResource(organizationId, eventId, upload).orElseThrow(IllegalArgumentException::new);
    }

    //------------------
    @GetMapping("/resource/{name:.*}")
    public void outputContent(@PathVariable String name, Principal principal, HttpServletResponse response) throws IOException {
        checkAccess(principal);
        if (!uploadedResourceManager.hasResource(name)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        UploadedResource metadata = uploadedResourceManager.get(name);
        try (OutputStream os = response.getOutputStream()) {
            response.setContentType(metadata.getContentType());
            response.setContentLength(metadata.getContentSize());
            uploadedResourceManager.outputResource(name, os);
        }
    }

    @GetMapping("/resource-organization/{organizationId}/{name:.*}")
    public void outputContent(@PathVariable int organizationId, @PathVariable String name, Principal principal, HttpServletResponse response) throws IOException {
        checkAccess(organizationId, principal);
        if (!uploadedResourceManager.hasResource(organizationId, name)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        UploadedResource metadata = uploadedResourceManager.get(organizationId, name);
        try (OutputStream os = response.getOutputStream()) {
            response.setContentType(metadata.getContentType());
            response.setContentLength(metadata.getContentSize());
            uploadedResourceManager.outputResource(organizationId, name, os);
        }
    }

    @GetMapping("/resource-event/{organizationId}/{eventId}/{name:.*}")
    public void outputContent(@PathVariable int organizationId, @PathVariable int eventId, @PathVariable String name, Principal principal, HttpServletResponse response) throws IOException {
        checkAccess(organizationId, eventId, principal);
        if (!uploadedResourceManager.hasResource(organizationId, eventId, name)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        UploadedResource metadata = uploadedResourceManager.get(organizationId, eventId, name);
        try (OutputStream os = response.getOutputStream()) {
            response.setContentType(metadata.getContentType());
            response.setContentLength(metadata.getContentSize());
            uploadedResourceManager.outputResource(organizationId, eventId, name, os);
        }
    }

    //------------------

    @DeleteMapping("/resource/{name:.*}")
    public void delete(@PathVariable String name, Principal principal) {
        checkAccess(principal);
        uploadedResourceManager.deleteResource(name);
    }

    @DeleteMapping("/resource-organization/{organizationId}/{name:.*}")
    public void delete(@PathVariable int organizationId, @PathVariable String name, Principal principal) {
        checkAccess(organizationId, principal);
        uploadedResourceManager.deleteResource(organizationId, name);
    }

    @DeleteMapping("/resource-event/{organizationId}/{eventId}/{name:.*}")
    public void delete(@PathVariable int organizationId, @PathVariable int eventId, @PathVariable String name, Principal principal) {
        checkAccess(organizationId, eventId, principal);
        uploadedResourceManager.deleteResource(organizationId, eventId, name);
    }

    //------------------

    private void checkAccess(Principal principal) {
        accessService.ensureAdmin(principal);
    }

    /**
     * The access check of a resource scope: system (no organization), organization (no event) or event
     */
    private void checkScopeAccess(Integer organizationId, Integer eventId, Principal principal) {
        if (organizationId == null) {
            if (eventId != null) {
                throw new IllegalArgumentException("eventId requires organizationId");
            }
            checkAccess(principal);
        } else if (eventId == null) {
            checkAccess(organizationId, principal);
        } else {
            checkAccess(organizationId, eventId, principal);
        }
    }

    private void checkAccess(int organizationId, Principal principal) {
        accessService.checkOrganizationOwnership(principal, organizationId);
    }

    private void checkAccess(int organizationId, int eventId, Principal principal) {
        accessService.checkEventOwnership(principal, eventId, organizationId);
    }
}
