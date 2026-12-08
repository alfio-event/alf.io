import {css, html, LitElement, TemplateResult} from 'lit';
import {customElement, query, state} from 'lit/decorators.js';
import {repeat} from 'lit/directives/repeat.js';
import {when} from 'lit/directives/when.js';
import {TanStackFormController} from '@tanstack/lit-form';
import type {SlDialog, SlRequestCloseEvent, SlSelect, SlSwitch, SlTabGroup} from '@shoelace-style/shoelace';
import {ContentLanguage, DateTimeModification, LocalizedContent} from '../../model/purchase-context.ts';
import {EventFormat, TicketCategoryModificationPayload} from '../../model/event-modification.ts';
import {choiceCards as choiceCardsStyles, dialog as dialogStyles, form, modernLayout, row, textColors} from '../../styles.ts';
import {sectionCard} from '../../components/section-card.ts';
import {ChoiceCardOption, choiceCards} from '../../components/choice-cards.ts';
import {ConfigurationService} from '../../service/configuration.ts';
import {BADGE_COLORS, badgeSwatch, findBadgeColor} from '../../components/badge-color.ts';
import '../../components/multi-language-text.ts';
import type {MultiLanguageTextChange} from '../../components/multi-language-text.ts';
import '../event-detail/category-options.ts';
import type {CategoryOptions, CategoryOptionsTarget} from '../event-detail/category-options.ts';
import {errorMessage} from '../../service/helpers.ts';
import {
    BoundField,
    FormMountController,
    requiredValue,
    submitValidated,
    validatedInput,
    validatedSelect,
    validateWith,
} from '../../components/form-validation.ts';
import {browserTimeZone, IntervalZone, intervalFields, nowInZone} from '../../components/date-interval.ts';
import { t, tHtml, formatNumber } from '../../service/i18n';

/**
 * A ticket category of the event being created, as edited in the category dialog.
 * Dates are kept as datetime-local values ("yyyy-MM-ddTHH:mm", wall-clock in the event time zone)
 */
export interface CategoryDraft {
    // stable key for repeat()
    key: number;
    name: string;
    // '' = inherit from the event
    ticketAccessType: string;
    description: LocalizedContent;
    tokenGenerationRequested: boolean;
    bounded: boolean;
    maxTickets: string;
    inception: string;
    expiration: string;
    price: string;
    code: string;
    validCheckInFrom: string;
    validCheckInTo: string;
    ticketValidityStart: string;
    ticketValidityEnd: string;
    // ONCE_PER_EVENT | ONCE_PER_DAY
    ticketCheckInStrategy: string;
    // color shown by the check-in app on a successful scan, '' = none
    badgeColor: string;
    ordinal: number;
    // set when the category was copied from another event
    metadataCopiedFrom?: number;
    // Only untouched defaults follow subsequent event-level changes.
    inheritedFields?: Array<'expiration' | 'price' | 'ticketAccessType'>;
    currency?: string;
}

export interface CategoryDialogContext {
    format: EventFormat;
    freeOfCharge: boolean;
    currency: string;
    // wall-clock (datetime-local) begin/end of the event, for the default and the validation of the on-sale period
    eventBegin: string;
    eventEnd: string;
    // the time zone the dates of the event are expressed in
    timeZone: string;
    availableSeats: string;
    languages: ContentLanguage[];
    // locales currently selected for the event description
    selectedLocales: string[];
    descriptionMaxLength: number;
    baseUrl: string;
    shortName: string;
    // the other categories, to check the total of allocated seats
    categories: CategoryDraft[];
}

const CODE_PATTERN = /^[A-Za-z0-9_\-:@!$*,;]*$/;

/**
 * Converts a datetime-local value ("yyyy-MM-ddTHH:mm") to the {date, time} pair the backend expects.
 * Returns null for an empty value
 */
export function dateTimeLocalToModification(value: string): DateTimeModification | null {
    const trimmed = (value ?? '').trim();
    if (trimmed === '') {
        return null;
    }
    return {
        date: trimmed.substring(0, 10),
        time: trimmed.substring(11, 16),
    };
}

/**
 * Converts a wall-clock "yyyy-MM-dd HH:mm" value (as formattedInception & co.) to a datetime-local value
 */
export function wallClockToDateTimeLocal(value: string | null | undefined): string {
    if (value == null || value === '') {
        return '';
    }
    if (/^\d{4}-\d{2}-\d{2}[ T]\d{2}:\d{2}/.test(value)) {
        return value.substring(0, 10) + 'T' + value.substring(11, 16);
    }
    return '';
}

/**
 * A new category: on sale from now until the event starts, without a limit, price = regular price
 */
export function newCategoryDraft(eventBegin: string, regularPrice: string, format: EventFormat, ordinal: number, key: number, timeZone: string): CategoryDraft {
    // "now" in the zone the dates of the event are stored in, not the browser's
    let zone = timeZone;
    if (zone === '') {
        zone = browserTimeZone();
    }
    const nowLocal = nowInZone(zone);
    let ticketAccessType = '';
    if (format === 'HYBRID') {
        ticketAccessType = 'IN_PERSON';
    }
    return {
        key,
        name: '',
        ticketAccessType,
        description: {},
        tokenGenerationRequested: false,
        bounded: false,
        maxTickets: '',
        inception: nowLocal,
        expiration: eventBegin,
        price: regularPrice,
        code: '',
        validCheckInFrom: '',
        validCheckInTo: '',
        ticketValidityStart: '',
        ticketValidityEnd: '',
        ticketCheckInStrategy: 'ONCE_PER_EVENT',
        badgeColor: '',
        ordinal,
        inheritedFields: ['expiration', 'price', 'ticketAccessType'],
    };
}

export function categoryDraftToPayload(draft: CategoryDraft): TicketCategoryModificationPayload {
    const inception = dateTimeLocalToModification(draft.inception);
    const expiration = dateTimeLocalToModification(draft.expiration);
    let description: LocalizedContent | null = null;
    if (Object.keys(draft.description).length > 0) {
        description = draft.description;
    }
    let ticketAccessType: string | null = null;
    if (draft.ticketAccessType !== '') {
        ticketAccessType = draft.ticketAccessType;
    }
    let maxTickets = 0;
    if (draft.bounded) {
        maxTickets = Number.parseInt(draft.maxTickets, 10) || 0;
    }
    let price: number | null = null;
    if (draft.price.trim() !== '') {
        price = Number(draft.price);
    }
    let code: string | null = null;
    if (draft.code.trim() !== '') {
        code = draft.code.trim();
    }
    let metadata: { copiedFrom: number } | null = null;
    if (draft.metadataCopiedFrom != null) {
        metadata = { copiedFrom: draft.metadataCopiedFrom };
    }
    return {
        name: draft.name.trim(),
        ticketAccessType,
        maxTickets,
        inception: inception ?? { date: '', time: '' },
        expiration: expiration ?? { date: '', time: '' },
        description,
        price,
        tokenGenerationRequested: draft.tokenGenerationRequested,
        bounded: draft.bounded,
        code,
        ordinal: draft.ordinal,
        validCheckInFrom: dateTimeLocalToModification(draft.validCheckInFrom),
        validCheckInTo: dateTimeLocalToModification(draft.validCheckInTo),
        ticketValidityStart: dateTimeLocalToModification(draft.ticketValidityStart),
        ticketValidityEnd: dateTimeLocalToModification(draft.ticketValidityEnd),
        ticketCheckInStrategy: draft.ticketCheckInStrategy || 'ONCE_PER_EVENT',
        badgeColor: draft.badgeColor || null,
        metadata,
    };
}

export type CategoryDialogTab = 'general' | 'validity' | 'options';

type ValidityMode = 'event' | 'custom';
type CheckInMode = 'anytime' | 'custom';

const VALIDITY_CHOICES: ChoiceCardOption<ValidityMode>[] = [
    {
        value: 'event',
        icon: 'calendar-range',
        title: t('admin.category-dialog.validity.event'),
        description: t('admin.category-dialog.validity.event.description'),
    },
    {
        value: 'custom',
        icon: 'calendar-day',
        title: t('admin.category-dialog.validity.custom'),
        description: t('admin.category-dialog.validity.custom.description'),
    },
];

const CHECK_IN_CHOICES: ChoiceCardOption<CheckInMode>[] = [
    {
        value: 'anytime',
        icon: 'clock',
        title: t('admin.category-dialog.check-in.any-time'),
        description: t('admin.category-dialog.check-in.any-time.description'),
    },
    {
        value: 'custom',
        icon: 'clock-history',
        title: t('admin.category-dialog.check-in.specific-times'),
        description: t('admin.category-dialog.check-in.specific-times.description'),
    },
];

const CHECK_IN_STRATEGY_CHOICES: ChoiceCardOption<string>[] = [
    {
        value: 'ONCE_PER_EVENT',
        icon: 'ticket-perforated',
        title: t('admin.category-dialog.check-in.once'),
        description: t('admin.category-dialog.check-in.once.description'),
    },
    {
        value: 'ONCE_PER_DAY',
        icon: 'person-badge',
        title: t('admin.category-dialog.check-in.every-day'),
        description: t('admin.category-dialog.check-in.every-day.description'),
    },
];

function hasValue(value: string): boolean {
    return value.trim() !== '';
}

/**
 * The options of an existing category, edited in a second tab of the dialog
 */
export interface CategoryDialogOptions {
    configuration?: CategoryOptionsTarget;
    // the tab displayed when the dialog opens
    tab?: CategoryDialogTab;
}

const TICKET_ACCESS_TYPES = [
    { value: 'IN_PERSON', label: t('admin.event.format.in-person') },
    { value: 'ONLINE', label: t('admin.event.format.online') },
];

// the fields of each tab, to open the one with the first error after a failed submit
const GENERAL_TAB_FIELDS = ['name', 'ticketAccessType', 'maxTickets', 'inception', 'expiration', 'price', 'code'] as const;
const VALIDITY_TAB_FIELDS = ['ticketValidityStart', 'ticketValidityEnd', 'validCheckInFrom', 'validCheckInTo'] as const;

/**
 * Dialog to add or edit a ticket category. open() resolves with the edited draft, or with null when the
 * user cancels. For an existing category, the dialog can also edit its options (second tab): they are
 * saved by the dialog itself, before it resolves
 */
@customElement('alfio-event-category-dialog')
export class EventCategoryDialog extends LitElement {

    @query('sl-dialog') private dialog?: SlDialog;
    @query('sl-tab-group') private tabGroup?: SlTabGroup;
    @query('alfio-category-options') private options?: CategoryOptions;

    @state() private isOpen = false;
    @state() private context: CategoryDialogContext | null = null;
    // decided when the dialog opens, so that typing the name of a new category doesn't change it
    @state() private label = t('admin.category-dialog.new');
    @state() private optionsTarget: CategoryOptionsTarget | null = null;
    @state() private saving = false;
    @state() private saveError: string | null = null;
    // the tab displayed when the dialog opens
    @state() private initialTab: CategoryDialogTab = 'general';
    // whether the ticket validity and the check-in window differ from the dates of the event
    @state() private validityMode: ValidityMode = 'event';
    @state() private checkInMode: CheckInMode = 'anytime';
    @state() private badgeColorLoading = false;
    @state() private badgeColorError: string | null = null;
    // discards the badge color loaded for a previous opening
    private openCount = 0;
    // the draft being edited: key, ordinal and the other fields the form doesn't touch
    private editedDraft: CategoryDraft | null = null;

    private resolve: ((result: CategoryDraft | null) => void) | null = null;

    readonly #form = new TanStackFormController(this, {
        defaultValues: newCategoryDraft('', '', 'IN_PERSON', 1, 0, ''),
        onSubmit: async ({value}) => {
            await this.saveDraft(value);
        },
    });

    // the dates of the category are wall-clock values in the time zone of the event
    readonly #saleInterval = new IntervalZone(this, () => this.context?.timeZone ?? '');
    readonly #validityInterval = new IntervalZone(this, () => this.context?.timeZone ?? '');
    readonly #checkInInterval = new IntervalZone(this, () => this.context?.timeZone ?? '');

    constructor() {
        super();
        new FormMountController(this, this.#form.api);
    }

    static readonly styles = [
        dialogStyles,
        modernLayout,
        form,
        row,
        textColors,
        choiceCardsStyles,
        css`
            :host {
                display: block;
            }
            .dialog-form {
                display: grid;
                gap: var(--sl-spacing-medium);
            }
            .dialog-form .section-card {
                margin-bottom: 0;
            }
            .form-error-text {
                color: var(--sl-color-danger-600);
                font-size: var(--sl-font-size-small);
                margin-top: var(--sl-spacing-x-small);
            }
            .access-url code {
                overflow-wrap: anywhere;
            }
            sl-input.error, sl-select.error, sl-textarea.error {
                --sl-input-border-color: var(--sl-color-danger-600);
            }
            sl-tab-group::part(body) {
                padding-top: var(--sl-spacing-medium);
            }
            .save-error {
                margin-top: var(--sl-spacing-medium);
            }
            .validity-note {
                margin: 0;
            }
            .badge-swatch {
                display: inline-block;
                width: 1rem;
                height: 1rem;
                border-radius: var(--sl-border-radius-circle);
                border: 1px solid var(--sl-color-neutral-300);
            }
        `,
    ];

    /**
     * Opens the dialog to edit the given draft (a fresh one when adding a category)
     */
    public async open(context: CategoryDialogContext, existing: CategoryDraft, options: CategoryDialogOptions = {}): Promise<CategoryDraft | null> {
        // the previous category is still closing (e.g. "Add category" clicked right after a save): reopening the
        // dialog during its closing animation would leave it half closed, so the new one opens once it has ended
        const closing = this.dialog;
        if (this.isOpen && closing != null && !closing.open) {
            await new Promise<void>((resolve) => closing.addEventListener('sl-after-hide', (e) => {
                if (e.target === closing) {
                    resolve();
                }
            }));
        }
        this.context = context;
        this.optionsTarget = options.configuration ?? null;
        this.initialTab = options.tab ?? 'general';
        this.saveError = null;
        this.saving = false;
        // a new category gets one empty description per language selected for the event
        const description: LocalizedContent = { ...existing.description };
        for (const locale of context.selectedLocales) {
            if (description[locale] == null) {
                description[locale] = '';
            }
        }
        this.editedDraft = existing;
        const values: CategoryDraft = { ...existing, description };
        // also the default values, so that isDirty tells what the user touched in this opening
        this.#form.api.update({ ...this.#form.api.options, defaultValues: values });
        this.#form.api.reset(values);
        this.validityMode = 'event';
        if (hasValue(existing.ticketValidityStart) || hasValue(existing.ticketValidityEnd)) {
            this.validityMode = 'custom';
        }
        this.checkInMode = 'anytime';
        if (hasValue(existing.validCheckInFrom) || hasValue(existing.validCheckInTo)) {
            this.checkInMode = 'custom';
        }
        this.loadBadgeColor(options.configuration);
        this.label = t('admin.category-dialog.new');
        if (existing.name.trim() !== '') {
            this.label = t('admin.category-dialog.edit', existing.name);
        }
        this.isOpen = true;
        const promise = new Promise<CategoryDraft | null>((resolve) => {
            this.resolve = resolve;
        });
        // render the content only while the dialog is open
        void this.updateComplete.then(() => this.dialog?.show());
        return promise;
    }

    private get values(): CategoryDraft {
        return this.#form.api.state.values;
    }

    private get submitted(): boolean {
        return this.#form.api.state.submissionAttempts > 0;
    }

    protected render(): TemplateResult {
        const context = this.context;
        if (!this.isOpen || context == null) {
            return html``;
        }
        const draft = this.values;
        const hybrid = context.format === 'HYBRID' || draft.ticketAccessType !== '';
        return html`
            <sl-dialog class="responsive-dialog" style="--alfio-dialog-max-width: 60rem" label=${this.label}
                       @sl-request-close=${this.onRequestClose} @sl-after-hide=${this.onAfterHide}>
                ${this.renderBody(this.renderValidity(context), html`<form class="dialog-form" novalidate @submit=${this.onSubmit}>
                    ${sectionCard({ icon: 'tag', title: t('admin.category-dialog.base-information') }, html`
                        <div class="form-stack">
                            ${this.#form.field({ name: 'name', validators: validateWith(requiredValue) }, (field) =>
                                validatedInput(field, this.submitted, { id: 'name', name: 'name', label: t('admin.common.name') }))}
                            ${when(hybrid, () => this.#form.field({
                                name: 'ticketAccessType',
                                validators: validateWith((value) => this.validateAccessType(value)),
                            }, (field) => validatedSelect(field, this.submitted, { id: 'accessType', label: t('admin.category-dialog.access-type') }, html`
                                ${repeat(TICKET_ACCESS_TYPES, (type) => type.value, (type) => html`<sl-option value=${type.value}>${type.label}</sl-option>`)}
                            `)))}
                            ${this.#form.field({ name: 'description' }, (field) => html`
                                <alfio-multi-language-text
                                    label=${t('admin.common.description')}
                                    icon="text-paragraph"
                                    .card=${false}
                                    max-length=${context.descriptionMaxLength}
                                    .markdown=${true}
                                    .multiline=${true}
                                    .languages=${context.languages}
                                    .contextLanguages=${this.contextLanguages()}
                                    .value=${field.state.value ?? {}}
                                    @change=${(e: CustomEvent<MultiLanguageTextChange>) => field.handleChange(e.detail.value)}
                                ></alfio-multi-language-text>
                            `)}
                        </div>
                    `)}
                    ${sectionCard({ icon: 'ticket-perforated', title: t('admin.category-dialog.tickets-and-sales') }, html`
                        <div class="form-stack">
                            ${this.#form.field({ name: 'tokenGenerationRequested' }, (field) => html`
                                <sl-select id="tokenGenerationRequested" label=${t('admin.category-dialog.visibility')} required hoist
                                           help-text=${this.visibilityHelp(field.state.value)}
                                           .value=${this.visibilityValue(field.state.value)}
                                           @sl-change=${(e: Event) => this.onVisibilityChange(field, e)}>
                                    <sl-option value="public">${t('admin.category-dialog.visibility.public')}</sl-option>
                                    <sl-option value="hidden">${t('admin.event.status.unlisted')}</sl-option>
                                </sl-select>
                            `)}
                            ${this.#form.field({ name: 'bounded' }, (field) => html`
                                <sl-switch id="bounded" ?checked=${field.state.value} ?disabled=${draft.tokenGenerationRequested}
                                           help-text=${this.limitHelp(draft)}
                                           @sl-change=${(e: Event) => field.handleChange((e.target as SlSwitch).checked)}>${t('admin.category-dialog.limit')}</sl-switch>
                            `)}
                            ${when(draft.bounded, () => this.#form.field({
                                name: 'maxTickets',
                                validators: {
                                    ...validateWith((value) => this.validateMaxTickets(value)),
                                    onChangeListenTo: ['bounded'],
                                },
                            }, (field) => validatedInput(field, this.submitted, {
                                id: 'maxTickets',
                                name: 'maxTickets',
                                label: t('admin.category-dialog.max-tickets'),
                                type: 'number',
                                min: '1',
                            })))}
                            ${intervalFields({
                                form: this.#form,
                                zone: this.#saleInterval,
                                submitted: this.submitted,
                                startName: 'inception',
                                endName: 'expiration',
                                startLabel: t('admin.category-dialog.on-sale-from'),
                                endLabel: t('admin.category-dialog.on-sale-until'),
                                startId: 'inception',
                                endId: 'expiration',
                                // the sale closes when the event begins: moving its start must not move its end
                                endAfterStartMessage: t('admin.category-dialog.error.sale-order'),
                                validateEnd: (value) => {
                                    if (context.eventEnd !== '' && value > context.eventEnd) {
                                        return t('admin.category-dialog.error.sale-after-event');
                                    }
                                    return undefined;
                                },
                            })}
                            ${when(!context.freeOfCharge, () => this.#form.field({
                                name: 'price',
                                validators: validateWith((value) => this.validatePrice(value)),
                            }, (field) => validatedInput(field, this.submitted, {
                                id: 'price',
                                name: 'price',
                                label: t('admin.category-dialog.price'),
                                type: 'number',
                                min: '0',
                                suffix: context.currency,
                            })))}
                        </div>
                    `)}
                    ${sectionCard({ icon: 'link-45deg', title: t('admin.category-dialog.direct-link') }, html`
                        <div class="form-stack">
                            ${this.#form.field({ name: 'code', validators: validateWith((value) => this.validateCode(value)) }, (field) =>
                                validatedInput(field, this.submitted, {
                                    id: 'code',
                                    name: 'code',
                                    label: t('admin.category-dialog.code'),
                                    placeholder: t('admin.category-dialog.code.placeholder'),
                                    optional: true,
                                    helpText: t('admin.category-dialog.code.help'),
                                }))}
                            ${when(draft.code.trim() !== '', () => html`
                                <p class="text-muted access-url">${tHtml('admin.category-dialog.access-url', html`<code>${context.baseUrl}/e/${context.shortName}/c/${draft.code.trim()}</code>`)}</p>
                            `)}
                        </div>
                    `)}
                </form>`)}
                ${when(this.saveError != null, () => html`
                    <sl-alert class="save-error" variant="danger" open closable @sl-after-hide=${() => { this.saveError = null; }}>
                        <sl-icon slot="icon" name="exclamation-triangle"></sl-icon>
                        ${this.saveError}
                    </sl-alert>
                `)}
                <div slot="footer">
                    <sl-divider></sl-divider>
                    <div class="row" style="--alfio-row-cols: 3">
                        <sl-button variant="default" size="large" @click=${this.cancel}>${t('admin.common.cancel')}</sl-button>
                        <div></div>
                        <sl-button id="category-save" variant="warning" size="large" ?loading=${this.saving} ?disabled=${this.saving} @click=${this.onSubmit}>${t('admin.common.save')}</sl-button>
                    </div>
                </div>
            </sl-dialog>
        `;
    }

    /**
     * The tabs of the dialog: the form of the category, its ticket validity and, for an existing category, its options
     */
    private renderBody(validity: TemplateResult, general: TemplateResult): TemplateResult {
        const target = this.optionsTarget;
        return html`
            <sl-tab-group>
                <sl-tab slot="nav" panel="general" class="general-tab" ?active=${this.initialTab === 'general'}>${t('admin.category-dialog.tab.general')}</sl-tab>
                <sl-tab slot="nav" panel="validity" class="validity-tab" ?active=${this.initialTab === 'validity'}>${t('admin.category-dialog.tab.validity')}</sl-tab>
                ${when(target != null, () => html`
                    <sl-tab slot="nav" panel="options" class="options-tab" ?active=${this.initialTab === 'options'}>${t('admin.categories.options')}</sl-tab>
                `)}
                <sl-tab-panel name="general">${general}</sl-tab-panel>
                <sl-tab-panel name="validity">${validity}</sl-tab-panel>
                ${when(target != null, () => html`
                    <sl-tab-panel name="options">
                        <alfio-category-options .target=${target}></alfio-category-options>
                    </sl-tab-panel>
                `)}
            </sl-tab-group>
        `;
    }

    /**
     * When the ticket is valid (shown on the ticket) and how attendees check in
     */
    private renderValidity(context: CategoryDialogContext): TemplateResult {
        const draft = this.values;
        let validityPanel: TemplateResult | undefined;
        if (this.validityMode === 'custom') {
            validityPanel = intervalFields({
                form: this.#form,
                zone: this.#validityInterval,
                submitted: this.submitted,
                startName: 'ticketValidityStart',
                endName: 'ticketValidityEnd',
                startLabel: t('admin.category-dialog.valid-from'),
                endLabel: t('admin.category-dialog.valid-until'),
                startId: 'ticketValidityStart',
                endId: 'ticketValidityEnd',
                appliesWhen: () => this.validityMode === 'custom',
                endAfterStartMessage: t('admin.category-dialog.error.validity-order'),
                validateStart: (value) => {
                    if (context.eventBegin !== '' && value < context.eventBegin) {
                        return t('admin.category-dialog.error.validity-before-event');
                    }
                    return undefined;
                },
                validateEnd: (value) => {
                    if (context.eventEnd !== '' && value > context.eventEnd) {
                        return t('admin.category-dialog.error.validity-after-event');
                    }
                    return undefined;
                },
            });
        }
        let checkInPanel: TemplateResult | undefined;
        if (this.checkInMode === 'custom') {
            checkInPanel = intervalFields({
                form: this.#form,
                zone: this.#checkInInterval,
                submitted: this.submitted,
                startName: 'validCheckInFrom',
                endName: 'validCheckInTo',
                startLabel: t('admin.category-dialog.check-in-from'),
                endLabel: t('admin.category-dialog.check-in-until'),
                startId: 'validCheckInFrom',
                endId: 'validCheckInTo',
                appliesWhen: () => this.checkInMode === 'custom',
                endAfterStartMessage: t('admin.category-dialog.error.check-in-order'),
                validateEnd: (value) => {
                    if (context.eventEnd !== '' && value > context.eventEnd) {
                        return t('admin.category-dialog.error.check-in-after-event');
                    }
                    if (context.eventBegin !== '' && value <= context.eventBegin) {
                        return t('admin.category-dialog.error.check-in-before-event');
                    }
                    return undefined;
                },
            });
        }
        return html`
            <div class="dialog-form">
                ${sectionCard({ icon: 'calendar-check', title: t('admin.category-dialog.validity') }, html`
                    <div class="form-stack">
                        ${choiceCards({
                            name: 'ticket-validity',
                            label: t('admin.category-dialog.validity.question'),
                            value: this.validityMode,
                            options: VALIDITY_CHOICES,
                            className: 'validity-choice',
                            panel: validityPanel,
                        }, mode => this.onValidityModeChange(mode))}
                        <p class="text-muted validity-note">${t('admin.category-dialog.validity.note')}</p>
                    </div>
                `)}
                ${sectionCard({ icon: 'qr-code-scan', title: t('admin.page-title.check-in') }, html`
                    <div class="form-stack">
                        ${choiceCards({
                            name: 'check-in-window',
                            label: t('admin.category-dialog.check-in.when'),
                            value: this.checkInMode,
                            options: CHECK_IN_CHOICES,
                            className: 'check-in-choice',
                            panel: checkInPanel,
                        }, mode => this.onCheckInModeChange(mode))}
                        ${when(this.isMultiDay(context), () => this.#form.field({ name: 'ticketCheckInStrategy' }, (field) => choiceCards({
                            name: 'check-in-strategy',
                            label: t('admin.category-dialog.check-in.how-often'),
                            value: field.state.value,
                            options: CHECK_IN_STRATEGY_CHOICES,
                            className: 'check-in-strategy-choice',
                        }, strategy => field.handleChange(strategy))))}
                        ${this.renderBadgeColor(draft)}
                    </div>
                `)}
            </div>
        `;
    }

    private renderBadgeColor(draft: CategoryDraft): TemplateResult {
        let help = t('admin.category-dialog.badge-color.help');
        if (this.badgeColorLoading) {
            help = t('admin.category-dialog.badge-color.loading');
        }
        if (this.badgeColorError != null) {
            help = this.badgeColorError;
        }
        const selected = findBadgeColor(draft.badgeColor);
        return html`
            ${this.#form.field({ name: 'badgeColor' }, (field) => html`
                <sl-select id="badgeColor" label=${t('admin.category-dialog.badge-color')} placeholder=${t('admin.category-dialog.badge-color.none')} hoist
                           help-text=${help}
                           ?disabled=${this.badgeColorLoading || this.badgeColorError != null}
                           .value=${field.state.value}
                           @sl-change=${(e: Event) => field.handleChange(String((e.target as SlSelect).value))}>
                    ${when(selected != null, () => badgeSwatch(selected!, 'prefix'))}
                    ${repeat(BADGE_COLORS, c => c.value, c => html`
                        <sl-option value=${c.value}>
                            ${badgeSwatch(c, 'prefix')}
                            ${c.label}
                        </sl-option>
                    `)}
                </sl-select>
            `)}
        `;
    }

    /**
     * Multi-day events can ask attendees to check in every day
     */
    private isMultiDay(context: CategoryDialogContext): boolean {
        if (context.eventBegin === '' || context.eventEnd === '') {
            return false;
        }
        return context.eventBegin.substring(0, 10) !== context.eventEnd.substring(0, 10);
    }

    /**
     * The badge color is part of the event's check-in settings: load it for an existing category
     */
    private loadBadgeColor(configuration: CategoryOptionsTarget | undefined): void {
        this.openCount++;
        this.badgeColorError = null;
        this.badgeColorLoading = false;
        if (configuration == null) {
            return;
        }
        const openCount = this.openCount;
        this.badgeColorLoading = true;
        ConfigurationService.loadBadgeColor(configuration.eventName, configuration.categoryId)
            .then(color => {
                if (openCount !== this.openCount || !this.isOpen) {
                    return;
                }
                this.#form.api.setFieldValue('badgeColor', color);
            })
            .catch(error => {
                if (openCount === this.openCount) {
                    this.badgeColorError = errorMessage(error, t('admin.category-dialog.badge-color.load-failed'));
                }
            })
            .finally(() => {
                if (openCount === this.openCount) {
                    this.badgeColorLoading = false;
                }
            });
    }

    private onValidityModeChange(mode: ValidityMode): void {
        this.validityMode = mode;
        const context = this.context;
        if (mode !== 'custom' || context == null) {
            return;
        }
        // start from the dates of the event, so that only the different one needs to be changed
        if (!hasValue(this.values.ticketValidityStart)) {
            this.#form.api.setFieldValue('ticketValidityStart', context.eventBegin);
        }
        if (!hasValue(this.values.ticketValidityEnd)) {
            this.#form.api.setFieldValue('ticketValidityEnd', context.eventEnd);
        }
    }

    private onCheckInModeChange(mode: CheckInMode): void {
        this.checkInMode = mode;
        const context = this.context;
        if (mode !== 'custom' || context == null) {
            return;
        }
        // start from the validity of the ticket
        let defaultFrom = context.eventBegin;
        let defaultTo = context.eventEnd;
        if (this.validityMode === 'custom') {
            defaultFrom = this.values.ticketValidityStart;
            defaultTo = this.values.ticketValidityEnd;
        }
        if (!hasValue(this.values.validCheckInFrom)) {
            this.#form.api.setFieldValue('validCheckInFrom', defaultFrom);
        }
        if (!hasValue(this.values.validCheckInTo)) {
            this.#form.api.setFieldValue('validCheckInTo', defaultTo);
        }
    }

    // ---------- validators ----------

    private validateAccessType(value: unknown): string | undefined {
        const context = this.context;
        if (context == null) {
            return undefined;
        }
        const accessType = String(value ?? '');
        if (context.format !== 'HYBRID' && accessType !== '' && accessType !== context.format) {
            return t('admin.category-dialog.error.access-type-format');
        }
        if (context.format === 'HYBRID' && accessType === '') {
            return t('admin.validation.select-option');
        }
        return undefined;
    }

    private validateMaxTickets(value: unknown): string | undefined {
        const context = this.context;
        if (context == null || !this.values.bounded) {
            return undefined;
        }
        const text = String(value ?? '').trim();
        const maxTickets = Number.parseInt(text, 10);
        if (text === '' || Number.isNaN(maxTickets) || maxTickets < 1) {
            return t('admin.category-dialog.error.max-tickets');
        }
        const seats = Number.parseInt(context.availableSeats, 10);
        const others = context.categories
            .filter((c) => c.key !== this.values.key && c.bounded)
            .reduce((sum, c) => sum + (Number.parseInt(c.maxTickets, 10) || 0), 0);
        if (!Number.isNaN(seats) && others + maxTickets > seats) {
            return t('admin.event-form.categories.too-many-seats', formatNumber(seats));
        }
        return undefined;
    }

    private validatePrice(value: unknown): string | undefined {
        const context = this.context;
        if (context == null || context.freeOfCharge) {
            return undefined;
        }
        const text = String(value ?? '').trim();
        const price = Number(text);
        if (text === '' || Number.isNaN(price) || price < 0) {
            return t('admin.category-dialog.error.price');
        }
        return undefined;
    }

    private validateCode(value: unknown): string | undefined {
        const code = String(value ?? '').trim();
        if (code !== '' && !CODE_PATTERN.test(code)) {
            return t('admin.category-dialog.error.code');
        }
        return undefined;
    }

    private visibilityValue(tokenGenerationRequested: boolean): string {
        if (tokenGenerationRequested) {
            return 'hidden';
        }
        return 'public';
    }

    private visibilityHelp(tokenGenerationRequested: boolean): string {
        if (tokenGenerationRequested) {
            return t('admin.category-dialog.visibility.hidden.help');
        }
        return t('admin.category-dialog.visibility.public.help');
    }

    private limitHelp(draft: CategoryDraft): string {
        if (draft.tokenGenerationRequested) {
            return t('admin.category-dialog.limit.unlisted-help');
        }
        return t('admin.category-dialog.limit.help');
    }

    /**
     * The languages already selected for the event, so that the category description
     * starts with the same translations
     */
    private contextLanguages(): ContentLanguage[] {
        const context = this.context;
        if (context == null) {
            return [];
        }
        return context.languages.filter((l) => context.selectedLocales.includes(l.locale));
    }

    private onVisibilityChange(field: BoundField<boolean>, e: Event): void {
        const hidden = (e.target as SlSelect).value === 'hidden';
        field.handleChange(hidden);
        // an unlisted category always has a limit: each ticket gets its own invitation code
        if (hidden) {
            this.#form.api.setFieldValue('bounded', true);
        }
    }

    private onSubmit = async (e: Event): Promise<void> => {
        e.preventDefault();
        if (this.context == null || this.saving) {
            return;
        }
        if (!await submitValidated(this.#form.api)) {
            this.showTabWithErrors();
        }
    };

    /**
     * After a failed submit, opens the tab holding the first invalid field
     */
    private showTabWithErrors(): void {
        const hasError = (names: readonly string[]): boolean => names.some((name) => {
            const meta = this.#form.api.getFieldMeta(name as 'name');
            return (meta?.errors ?? []).some((error) => error != null && error !== '');
        });
        if (hasError(GENERAL_TAB_FIELDS)) {
            this.tabGroup?.show('general');
            return;
        }
        if (hasError(VALIDITY_TAB_FIELDS)) {
            this.tabGroup?.show('validity');
        }
    }

    /**
     * Called by the form once all the fields are valid: saves the options tab (existing category),
     * then resolves open() with the edited draft
     */
    private async saveDraft(values: CategoryDraft): Promise<void> {
        const context = this.context;
        const existing = this.editedDraft;
        if (context == null || existing == null) {
            return;
        }
        const options = this.options;
        if (options != null) {
            if (!options.validate()) {
                this.tabGroup?.show('options');
                return;
            }
            this.saving = true;
            this.saveError = null;
            try {
                await options.save();
            } catch (error) {
                this.saveError = errorMessage(error, t('admin.category-dialog.save-options-failed'));
                return;
            } finally {
                this.saving = false;
            }
        }
        const saved: CategoryDraft = { ...existing, ...values, currency: context.currency };
        // only the defaults the user did not touch keep following the event
        const dirty = (name: 'expiration' | 'price' | 'ticketAccessType'): boolean =>
            this.#form.api.getFieldMeta(name)?.isDirty === true;
        if (existing.inheritedFields != null) {
            saved.inheritedFields = existing.inheritedFields.filter((inherited) => !dirty(inherited));
        }
        // the dates of the event apply
        if (this.validityMode === 'event') {
            saved.ticketValidityStart = '';
            saved.ticketValidityEnd = '';
        }
        if (this.checkInMode === 'anytime') {
            saved.validCheckInFrom = '';
            saved.validCheckInTo = '';
        }
        this.closeWith(saved);
    }

    private onRequestClose = (e: SlRequestCloseEvent): void => {
        // the dialog closes only from X and Cancel, so a stray click doesn't discard the input
        if (e.detail.source === 'overlay') {
            e.preventDefault();
        }
    };

    private onAfterHide = (e: Event): void => {
        if (e.target !== e.currentTarget) {
            return;
        }
        this.isOpen = false;
        this.context = null;
        this.optionsTarget = null;
        this.saveError = null;
        this.editedDraft = null;
        const resolve = this.resolve;
        this.resolve = null;
        // still pending: the dialog was closed without saving
        resolve?.(null);
    };

    private cancel = (): void => {
        void this.dialog?.hide();
    };

    private closeWith(draft: CategoryDraft): void {
        const resolve = this.resolve;
        this.resolve = null;
        resolve?.(draft);
        void this.dialog?.hide();
    }
}

declare global {
    interface HTMLElementTagNameMap {
        'alfio-event-category-dialog': EventCategoryDialog;
    }
}
