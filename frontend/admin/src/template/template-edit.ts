import {css, html, LitElement, TemplateResult} from 'lit';
import {customElement, property, state} from 'lit/decorators.js';
import {repeat} from 'lit/directives/repeat.js';
import {when} from 'lit/directives/when.js';
import {Task} from '@lit/task';
import {ContentLanguage} from '../model/purchase-context.ts';
import {HtmlTemplatePreview, ResourceScope, TemplateDescriptor, templateContextInfo, templateRecipientInfo, TemplateOverride} from '../model/template.ts';
import {TemplateService} from '../service/template.ts';
import {EventService} from '../service/event.ts';
import {dispatchFeedback} from '../model/dom-events.ts';
import {ConfirmationDialogService} from '../service/confirmation-dialog.ts';
import {downloadFile, errorMessage, responseErrorMessage} from '../service/helpers.ts';
import {badges, base, modernLayout, row, textColors} from '../styles.ts';
import {taskContent} from '../components/task-content.ts';
import {sectionCard} from '../components/section-card.ts';
import {externalLink} from '../components/external-link.ts';
import '../components/code-editor.ts';
import {mustacheLanguage} from './mustache-language.ts';
import {mjmlLanguage} from './mjml-language.ts';
import { t } from '../service/i18n';

interface LocaleEdit {
    language: ContentLanguage;
    locale: string;
    // the default content of the template for this locale
    templateBody: string;
    // the content restored by Reset: the override if present, the default template otherwise
    original: string;
    // the current content of the editor
    current: string;
    override: TemplateOverride | null;
    previewMode: boolean;
    previewText: string;
    // a binary preview (e.g. a PDF) has been downloaded: saving is allowed
    binaryPreview: boolean;
    // HTML templates: a customized text version, which is sent as plain text as long as there is no HTML override
    textOverride: TemplateOverride | null;
    // HTML templates: the last preview, with the HTML and the text generated from it
    htmlPreview: HtmlTemplatePreview | null;
    // HTML templates: the preview shows the text version instead of the HTML
    previewShowsText: boolean;
}

interface LoadedData {
    scope: ResourceScope;
    locales: LocaleEdit[];
    // the template in the list of overridable templates, with its context; null if the name is unknown
    descriptor: TemplateDescriptor | null;
    // a multipart e-mail: the editor edits the MJML source of its HTML version, the text version is generated
    html: boolean;
}

/**
 * Editor of an overridable template, with one tab per language.
 * Hosted by the "system-edit-resources", "organization-edit-resources" and "events.single.edit-resources"
 * routes of the AngularJS admin, through "data-system", "data-organization-id" or "data-event-name",
 * plus "data-resource-name".
 */
@customElement('alfio-template-edit')
export class TemplateEdit extends LitElement {

    @property({type: String, attribute: 'data-resource-name'}) resourceName = '';
    @property({type: Boolean, attribute: 'data-system'}) system = false;
    @property({type: Number, attribute: 'data-organization-id'}) organizationId?: number;
    @property({type: String, attribute: 'data-event-name'}) eventName = '';

    @state() private data: LoadedData | null = null;
    @state() private error: string | null = null;
    @state() private busyLocale: string | null = null;
    @state() private reloadCount = 0;

    private readonly mjml = mjmlLanguage();

    private readonly loadTask = new Task(this, {
        task: async ([resourceName, system, organizationId, eventName]): Promise<LoadedData> => {
            if (!this.ready) {
                // AngularJS has not interpolated the attributes yet: the next run will have them
                return new Promise<LoadedData>(() => {});
            }
            const scope = await this.resolveScope(system, organizationId, eventName);
            let languagesPromise: Promise<ContentLanguage[]>;
            if (scope.type === 'event') {
                languagesPromise = TemplateService.eventLanguages(eventName);
            } else {
                languagesPromise = TemplateService.allLanguages();
            }
            const [languages, descriptors] = await Promise.all([languagesPromise, TemplateService.listTemplates()]);
            const descriptor = descriptors.find((d) => d.name === resourceName) ?? null;
            const htmlTemplate = descriptor?.html ?? false;
            const locales = await Promise.all(languages.map((language) => this.loadLocale(scope, resourceName, language, htmlTemplate)));
            return {scope, locales, descriptor, html: htmlTemplate};
        },
        args: () => [this.resourceName, this.system, this.organizationId, this.eventName, this.reloadCount] as const,
        onComplete: (data) => {
            this.data = data;
        },
    });

    /**
     * False while AngularJS has not interpolated the attributes yet (e.g. data-resource-name="{{...}}")
     */
    private get ready(): boolean {
        if (this.resourceName === '' || this.resourceName.includes('{{') || this.eventName.includes('{{')) {
            return false;
        }
        if (!this.system && this.eventName === '' && (this.organizationId == null || Number.isNaN(this.organizationId))) {
            return false;
        }
        return true;
    }

    private async resolveScope(system: boolean, organizationId: number | undefined, eventName: string): Promise<ResourceScope> {
        if (system) {
            return {type: 'system'};
        }
        if (organizationId != null && !Number.isNaN(organizationId)) {
            return {type: 'organization', organizationId};
        }
        const {event} = await EventService.load(eventName);
        return {type: 'event', organizationId: event.organizationId, eventId: event.id};
    }

    private async loadLocale(scope: ResourceScope, resourceName: string, language: ContentLanguage, htmlTemplate: boolean): Promise<LocaleEdit> {
        const locale = language.locale;
        let templateBodyPromise: Promise<string>;
        if (htmlTemplate) {
            templateBodyPromise = TemplateService.mjmlBody(resourceName, locale);
        } else {
            templateBodyPromise = TemplateService.templateBody(resourceName, locale);
        }
        const [templateBody, overrides] = await Promise.all([
            templateBodyPromise,
            TemplateService.loadOverrides(scope, resourceName, locale),
        ]);
        if (htmlTemplate) {
            return newLocaleEdit(language, templateBody, overrides.html, overrides.text);
        }
        return newLocaleEdit(language, templateBody, overrides.text, null);
    }

    static readonly styles = [
        base,
        badges,
        textColors,
        modernLayout,
        row,
        css`
            :host {
                display: block;
            }
            .scope-description {
                margin: 0 0 var(--sl-spacing-medium);
            }
            sl-alert {
                margin-bottom: var(--sl-spacing-medium);
            }
            sl-alert.error-alert {
                margin: var(--sl-spacing-medium) 0 0;
            }
            alfio-code-editor {
                --alfio-code-editor-height: max(24rem, calc(100vh - 30rem));
            }
            .html-description {
                margin: 0 0 var(--sl-spacing-medium);
            }
            .text-override-actions {
                margin-top: var(--sl-spacing-small);
            }
            .preview-format {
                margin-bottom: var(--sl-spacing-small);
            }
            iframe.html-preview {
                display: block;
                width: 100%;
                height: max(24rem, calc(100vh - 30rem));
                border: 1px solid var(--sl-input-border-color);
                border-radius: var(--sl-input-border-radius);
                /* the e-mail sets its own colors */
                background: white;
            }
            pre.preview {
                margin: 0;
                padding: var(--sl-spacing-medium);
                border: 1px solid var(--sl-input-border-color);
                border-radius: var(--sl-input-border-radius);
                background: var(--sl-color-neutral-0);
                font-family: var(--sl-font-mono);
                font-size: var(--sl-font-size-small);
                line-height: 1.5;
                max-height: 32rem;
                overflow: auto;
                white-space: pre-wrap;
            }
            .editor-toolbar {
                display: flex;
                flex-wrap: wrap;
                justify-content: space-between;
                align-items: center;
                gap: var(--sl-spacing-small);
                margin-bottom: var(--sl-spacing-small);
            }
            .save-column {
                display: flex;
                flex-direction: column;
            }
            .save-hint {
                margin: var(--sl-spacing-2x-small) 0 0;
                font-size: var(--sl-font-size-x-small);
            }
            sl-tab sl-badge {
                margin-inline-start: var(--sl-spacing-2x-small);
            }
            .header-badge + .header-badge {
                margin-inline-start: var(--sl-spacing-2x-small);
            }
        `,
    ];

    render(): TemplateResult {
        return html`
            <div class="container">
                <div class="page-title-row">
                    <h1>${this.editTitle()}</h1>
                </div>
                <hr class="page-separator"/>
                ${taskContent(this.loadTask, this.data, t('admin.template.load-failed'),
                    (data) => this.renderEditor(data))}
            </div>
        `;
    }

    private renderEditor(data: LoadedData): TemplateResult {
        return sectionCard({icon: 'file-earmark-code', title: this.resourceName, badge: this.metadataBadges(data.descriptor)}, html`
            <p class="scope-description text-muted">${this.scopeDescription(data.scope)}</p>
            ${when(data.html, () => html`
                <p class="html-description">
                    ${t('admin.template.html.description')}
                    ${externalLink('https://documentation.mjml.io/', t('admin.template.html.documentation'))}
                </p>
            `)}
            ${when(data.scope.type === 'system', () => html`
                <sl-alert open variant="primary">
                    <sl-icon slot="icon" name="info-circle"></sl-icon>
                    ${t('admin.template.preview.system')}
                </sl-alert>
            `)}
            <sl-tab-group>
                ${repeat(data.locales, (l) => l.locale, (l, index) => html`
                    <sl-tab slot="nav" panel=${l.locale} ?active=${index === 0}>
                        ${l.language.displayLanguage || l.locale}
                        ${when(l.override != null, () => html`<sl-badge pill variant="primary" class="override-badge">${t('admin.translations.customized')}</sl-badge>`)}
                    </sl-tab>
                `)}
                ${repeat(data.locales, (l) => l.locale, (l, index) => html`
                    <sl-tab-panel name=${l.locale} ?active=${index === 0}>${this.renderLocale(data, l)}</sl-tab-panel>
                `)}
            </sl-tab-group>
        `);
    }

    /**
     * The page title: the human-readable description of the template when it is known,
     * the enum name otherwise. The card below keeps the enum name, which identifies the template.
     */
    private editTitle(): string {
        if (this.data?.descriptor != null && this.data.descriptor.description !== '') {
            return t('admin.template.edit', this.data.descriptor.description);
        }
        return t('admin.template.edit', this.resourceName);
    }

    /**
     * The badges of the template's metadata: the context (e.g. "Emails"), tying the editor to the
     * panel of the templates list the template was opened from, and the recipient (e.g. "attendee").
     */
    private metadataBadges(descriptor: TemplateDescriptor | null): TemplateResult | undefined {
        if (descriptor == null) {
            return undefined;
        }
        const badges = [html`<sl-badge pill variant="primary" class="header-badge">${templateContextInfo(descriptor.context).label}</sl-badge>`];
        if (descriptor.recipient != null) {
            const info = templateRecipientInfo(descriptor.recipient);
            badges.push(html`<sl-badge pill variant=${info.variant} class="header-badge">${info.label}</sl-badge>`);
        }
        return html`${badges}`;
    }

    private renderLocale(data: LoadedData, st: LocaleEdit): TemplateResult {
        const busy = this.busyLocale === st.locale;
        return html`
            ${when(data.html && st.override == null && st.textOverride != null, () => this.textOverrideNotice(data, st, busy))}
            <div class="editor-toolbar">
                <sl-button-group label=${t('admin.template.mode')}>
                    <sl-button size="small" variant=${this.modeVariant(!st.previewMode)} data-action="edit" ?disabled=${busy}
                               @click=${() => this.updateLocale(st.locale, {previewMode: false})}>
                        <sl-icon slot="prefix" name="pencil"></sl-icon>${t('admin.common.edit')}
                    </sl-button>
                    <sl-button size="small" variant=${this.modeVariant(st.previewMode)} data-action="preview"
                               ?loading=${busy && !st.previewMode} ?disabled=${busy || data.scope.type === 'system'}
                               @click=${() => this.previewFor(data, st)}>
                        <sl-icon slot="prefix" name="eye"></sl-icon>${t('admin.common.preview')}
                    </sl-button>
                </sl-button-group>
                <sl-button size="small" variant="default" data-action="reset" ?disabled=${busy} @click=${() => this.resetFor(st)}>${t('admin.common.reset')}</sl-button>
            </div>
            ${when(st.previewMode,
                () => this.renderPreview(st),
                () => html`
                    <alfio-code-editor
                        .language=${this.editorLanguage(data)}
                        .value=${st.current}
                        @value-changed=${(e: CustomEvent<string>) => this.updateLocale(st.locale, {current: e.detail})}>
                    </alfio-code-editor>
                `)}
            <!-- next to the buttons: the errors come from Save, Preview or Delete -->
            ${when(this.error != null, () => html`
                <sl-alert open variant="danger" class="error-alert">
                    <sl-icon slot="icon" name="exclamation-triangle"></sl-icon>
                    ${this.error}
                </sl-alert>
            `)}
            <sl-divider></sl-divider>
            <div class="row" style="--alfio-row-cols: 3">
                <div>
                    ${when(this.showDelete(data.scope, st), () => html`
                        <sl-button variant="danger" size="large" data-action="delete" ?disabled=${busy} @click=${() => this.deleteFor(data, st)}>
                            <sl-icon slot="prefix" name="trash"></sl-icon>${t('admin.common.delete')}
                        </sl-button>
                    `)}
                </div>
                <div></div>
                <div class="save-column">
                    <sl-button variant="warning" size="large" data-action="save" ?loading=${busy && st.previewMode} ?disabled=${busy || !this.canSave(data.scope, st)}
                               @click=${() => this.saveFor(data, st)}>${t('admin.common.save')}</sl-button>
                    ${when(!this.canSave(data.scope, st), () => html`
                        <p class="save-hint text-muted">${t('admin.template.preview-before-save')}</p>
                    `)}
                </div>
            </div>
        `;
    }

    /**
     * The selected mode of the Edit / Preview group is highlighted
     */
    private modeVariant(selected: boolean): 'primary' | 'default' {
        if (selected) {
            return 'primary';
        }
        return 'default';
    }

    private editorLanguage(data: LoadedData) {
        if (data.html) {
            return this.mjml;
        }
        return mustacheLanguage;
    }

    private renderPreview(st: LocaleEdit): TemplateResult {
        const preview = st.htmlPreview;
        if (preview == null) {
            return html`<pre class="preview">${st.previewText}</pre>`;
        }
        let format = 'html';
        if (st.previewShowsText) {
            format = 'text';
        }
        return html`
            ${when(!preview.htmlEnabled, () => html`
                <sl-alert open variant="primary">
                    <sl-icon slot="icon" name="info-circle"></sl-icon>
                    ${t('admin.template.html.disabled')}
                </sl-alert>
            `)}
            <sl-radio-group class="preview-format" size="small" label=${t('admin.template.html.preview-format')} value=${format}
                            @sl-change=${(e: Event) => this.updateLocale(st.locale, {previewShowsText: (e.target as HTMLInputElement).value === 'text'})}>
                <sl-radio-button value="html">${t('admin.template.html.preview-html')}</sl-radio-button>
                <sl-radio-button value="text">${t('admin.template.html.preview-text')}</sl-radio-button>
            </sl-radio-group>
            ${when(st.previewShowsText,
                () => html`<pre class="preview text-preview">${preview.text}</pre>`,
                // no scripts, no access to the admin: the e-mail is only displayed
                () => html`<iframe class="html-preview" sandbox="" title=${t('admin.template.html.preview-title')} .srcdoc=${preview.html}></iframe>`)}
        `;
    }

    /**
     * An HTML template with a customized text version and no HTML override is sent as plain text:
     * saving an HTML version replaces it. The text version can be deleted where it was saved.
     */
    private textOverrideNotice(data: LoadedData, st: LocaleEdit, busy: boolean): TemplateResult {
        return html`
            <sl-alert open variant="warning" class="text-override-alert">
                <sl-icon slot="icon" name="exclamation-triangle"></sl-icon>
                ${t('admin.template.html.text-override')}
                ${when(this.savedAtThisLevel(data.scope, st.textOverride),
                    () => html`
                        <div class="text-override-actions">
                            <sl-button variant="danger" size="small" data-action="delete-text" ?disabled=${busy}
                                       @click=${() => this.deleteTextOverrideFor(data, st)}>
                                <sl-icon slot="prefix" name="trash"></sl-icon>${t('admin.template.html.delete-text')}
                            </sl-button>
                        </div>
                    `,
                    () => html` ${t('admin.template.html.text-override.inherited')}`)}
            </sl-alert>
        `;
    }

    private updateLocale(locale: string, changes: Partial<LocaleEdit>): void {
        if (this.data == null) {
            return;
        }
        this.data = {
            ...this.data,
            locales: this.data.locales.map((l) => {
                if (l.locale === locale) {
                    return {...l, ...changes};
                }
                return l;
            }),
        };
    }

    /**
     * For organization and event templates, saving is allowed only after a successful preview,
     * which is also what reports a syntax error
     */
    private canSave(scope: ResourceScope, st: LocaleEdit): boolean {
        return scope.type === 'system' || st.previewMode || st.binaryPreview;
    }

    /**
     * The Delete button is shown only when the override was saved at this level:
     * an override inherited from the organization or the system cannot be deleted here
     */
    private showDelete(scope: ResourceScope, st: LocaleEdit): boolean {
        return this.savedAtThisLevel(scope, st.override);
    }

    private savedAtThisLevel(scope: ResourceScope, override: TemplateOverride | null): boolean {
        if (override == null) {
            return false;
        }
        const metadata = override.metadata;
        if (scope.type === 'event') {
            return metadata.eventId === scope.eventId;
        }
        if (scope.type === 'organization') {
            return metadata.organizationId === scope.organizationId && metadata.eventId == null;
        }
        return metadata.organizationId == null;
    }

    private async saveFor(data: LoadedData, st: LocaleEdit): Promise<void> {
        if (this.busyLocale != null) {
            return;
        }
        this.error = null;
        this.busyLocale = st.locale;
        try {
            let res: Response;
            if (data.html) {
                res = await TemplateService.saveHtml(data.scope, this.resourceName, st.locale, st.current);
            } else {
                res = await TemplateService.save(data.scope, TemplateService.fileName(this.resourceName, st.locale), st.current);
            }
            if (!res.ok) {
                throw new Error(await responseErrorMessage(res, t('admin.error.unexpected-status', res.status)));
            }
            dispatchFeedback({type: 'success', message: t('admin.template.saved', st.locale, this.resourceName)}, this);
            this.reloadCount++;
        } catch (e) {
            this.error = errorMessage(e, t('admin.template.save-failed'));
        } finally {
            this.busyLocale = null;
        }
    }

    private async deleteFor(data: LoadedData, st: LocaleEdit): Promise<void> {
        if (this.busyLocale != null) {
            return;
        }
        const confirmed = await ConfirmationDialogService.requestConfirm(
            t('admin.template.delete.title'),
            t('admin.template.delete.text', st.locale, this.resourceName),
            'danger');
        if (!confirmed) {
            return;
        }
        this.error = null;
        this.busyLocale = st.locale;
        try {
            let res: Response;
            if (data.html) {
                res = await TemplateService.removeHtml(data.scope, this.resourceName, st.locale);
            } else {
                res = await TemplateService.remove(data.scope, TemplateService.fileName(this.resourceName, st.locale));
            }
            if (!res.ok) {
                throw new Error(await responseErrorMessage(res, t('admin.error.unexpected-status', res.status)));
            }
            dispatchFeedback({type: 'success', message: t('admin.template.deleted', st.locale, this.resourceName)}, this);
            this.reloadCount++;
        } catch (e) {
            this.error = errorMessage(e, t('admin.template.delete-failed'));
        } finally {
            this.busyLocale = null;
        }
    }

    private async deleteTextOverrideFor(data: LoadedData, st: LocaleEdit): Promise<void> {
        if (this.busyLocale != null) {
            return;
        }
        const confirmed = await ConfirmationDialogService.requestConfirm(
            t('admin.template.html.delete-text.title'),
            t('admin.template.html.delete-text.text', st.locale, this.resourceName),
            'danger');
        if (!confirmed) {
            return;
        }
        this.error = null;
        this.busyLocale = st.locale;
        try {
            const res = await TemplateService.remove(data.scope, TemplateService.fileName(this.resourceName, st.locale));
            if (!res.ok) {
                throw new Error(await responseErrorMessage(res, t('admin.error.unexpected-status', res.status)));
            }
            dispatchFeedback({type: 'success', message: t('admin.template.html.text-deleted', st.locale, this.resourceName)}, this);
            this.reloadCount++;
        } catch (e) {
            this.error = errorMessage(e, t('admin.template.delete-failed'));
        } finally {
            this.busyLocale = null;
        }
    }

    private resetFor(st: LocaleEdit): void {
        // the error was about the content that Reset discards
        this.error = null;
        this.updateLocale(st.locale, {current: st.original, previewMode: false, previewText: '', htmlPreview: null});
    }

    private async previewFor(data: LoadedData, st: LocaleEdit): Promise<void> {
        if (this.busyLocale != null || data.scope.type === 'system') {
            return;
        }
        this.error = null;
        this.busyLocale = st.locale;
        try {
            if (data.html) {
                const htmlPreview = await TemplateService.previewHtml(this.resourceName, st.locale, data.scope, st.current);
                this.updateLocale(st.locale, {previewMode: true, htmlPreview, previewShowsText: false, binaryPreview: false});
                return;
            }
            const res = await TemplateService.preview(this.resourceName, st.locale, data.scope,
                TemplateService.fileName(this.resourceName, st.locale), st.current);
            if (!res.ok) {
                throw new Error(await responseErrorMessage(res, t('admin.error.unexpected-status', res.status)));
            }
            const contentType = res.headers.get('content-type') ?? '';
            if (contentType.startsWith('text/plain')) {
                const text = await res.text();
                this.updateLocale(st.locale, {previewMode: true, previewText: text, binaryPreview: false});
            } else {
                // a binary document, e.g. a PDF: download it
                const blob = await res.blob();
                const disposition = res.headers.get('content-disposition') ?? '';
                const fileName = disposition.match(/filename=(.*)$/)?.[1] ?? `${this.resourceName}.bin`;
                downloadFile(fileName, blob);
                this.updateLocale(st.locale, {binaryPreview: true, previewMode: false});
            }
        } catch (e) {
            this.error = errorMessage(e, t('admin.template.preview-failed'));
        } finally {
            this.busyLocale = null;
        }
    }

    private scopeDescription(scope: ResourceScope): string {
        if (scope.type === 'system') {
            return t('admin.template.scope.system');
        }
        if (scope.type === 'organization') {
            return t('admin.template.scope.organization', scope.organizationId);
        }
        return t('admin.template.scope.event', this.eventName);
    }
}

function newLocaleEdit(language: ContentLanguage, templateBody: string, override: TemplateOverride | null,
                       textOverride: TemplateOverride | null): LocaleEdit {
    let original = templateBody;
    if (override != null) {
        original = override.content;
    }
    return {
        language,
        locale: language.locale,
        templateBody,
        original,
        current: original,
        override,
        previewMode: false,
        previewText: '',
        binaryPreview: false,
        textOverride,
        htmlPreview: null,
        previewShowsText: false,
    };
}

declare global {
    interface HTMLElementTagNameMap {
        'alfio-template-edit': TemplateEdit;
    }
}
