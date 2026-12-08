import {css, html, LitElement, TemplateResult} from 'lit';
import {customElement, query, state} from 'lit/decorators.js';
import {repeat} from 'lit/directives/repeat.js';
import {when} from 'lit/directives/when.js';
import type {SlCheckbox, SlDialog, SlRequestCloseEvent} from '@shoelace-style/shoelace';
import {Task} from '@lit/task';
import {TanStackFormController} from '@tanstack/lit-form';
import {EventStatistic} from '../../model/event.ts';
import {AdditionalField} from '../../model/additional-field.ts';
import {AdditionalItem} from '../../model/additional-item.ts';
import {fetchJson} from '../../service/helpers.ts';
import {dialog as dialogStyles, form, modernLayout, row, textColors} from '../../styles.ts';
import {sectionCard} from '../../components/section-card.ts';
import {taskContent} from '../../components/task-content.ts';
import {
    FormMountController,
    requiredValue,
    submitValidated,
    validatedSelect,
    validateWith,
} from '../../components/form-validation.ts';
import {IntervalZone, intervalFields} from '../../components/date-interval.ts';
import '../../components/format-date.ts';
import { t } from '../../service/i18n';

/**
 * What the user picked in the copy dialog: the event to copy from, the dates of the new event,
 * and the additional fields/options to copy
 */
export interface CopyEventSelection {
    source: EventStatistic;
    // datetime-local values
    begin: string;
    end: string;
    additionalFields: AdditionalField[];
    additionalServices: AdditionalItem[];
}

export interface CopyEventDialogOptions {
    // short name of the event to preselect (?eventName=... route param)
    preselectShortName?: string;
    // current begin/end of the form, used as default for the new event dates
    currentBegin: string;
    currentEnd: string;
    // the time zone the dates of the form are expressed in
    timeZone: string;
}

interface LoadedEvents {
    events: EventStatistic[];
}

interface CopyFormValues {
    // the short name of the source event
    source: string;
    begin: string;
    end: string;
}

function itemTitle(item: AdditionalItem): string {
    const titles = item.title.filter((t) => t.type === 'TITLE');
    if (titles.length === 0) {
        return `#${item.id}`;
    }
    const first = titles[0];
    let label = t('admin.copy-event.additional-option', first.value);
    if (item.type === 'DONATION') {
        label = t('admin.copy-event.donation', first.value);
    }
    if (titles.length > 1) {
        label += ` (${titles.map((t) => t.locale).join(', ')})`;
    }
    return label;
}

/**
 * Dialog to pre-fill the create-event form from a previous event: pick the event and the dates
 * of the new one, and choose which additional fields and options to copy.
 * open() resolves with the selection, or with null when the user cancels
 */
@customElement('alfio-copy-event-dialog')
export class CopyEventDialog extends LitElement {

    @query('sl-dialog') private dialog?: SlDialog;

    @state() private isOpen = false;
    @state() private selectedEvent: EventStatistic | null = null;
    @state() private additionalFields: AdditionalField[] = [];
    @state() private additionalServices: AdditionalItem[] = [];
    @state() private selectedFieldNames: Set<string> = new Set();
    @state() private selectedServiceIds: Set<number> = new Set();

    @state() private preselectShortName = '';

    private formTimeZone = '';
    private resolve: ((result: CopyEventSelection | null) => void) | null = null;

    readonly #form = new TanStackFormController(this, {
        defaultValues: {source: '', begin: '', end: ''} as CopyFormValues,
        onSubmit: async ({value}) => {
            this.closeWith(value);
        },
    });

    // the dates of the new event, in the time zone it inherits from the source event
    readonly #interval = new IntervalZone(this, () => this.selectedEvent?.timeZone ?? this.formTimeZone);

    constructor() {
        super();
        new FormMountController(this, this.#form.api);
    }

    private readonly loadEventsTask = new Task(this, {
        task: async ([open, preselect]): Promise<LoadedEvents | null> => {
            if (!open) {
                return null;
            }
            const [active, expired] = await Promise.all([
                fetchJson<EventStatistic[]>('/admin/api/active-events'),
                fetchJson<EventStatistic[]>('/admin/api/expired-events'),
            ]);
            const events = [...active, ...expired];
            // preselect an event (?eventName=... route param) once the list is loaded
            if (preselect !== '') {
                const match = events.find((e) => e.shortName === preselect);
                if (match != null) {
                    await this.onEventSelected(match);
                }
            }
            return { events };
        },
        args: () => [this.isOpen, this.preselectShortName] as const,
    });

    static readonly styles = [
        dialogStyles,
        modernLayout,
        form,
        row,
        textColors,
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
            sl-checkbox {
                display: block;
                margin-top: var(--sl-spacing-x-small);
            }
            sl-input.error, sl-select.error {
                --sl-input-border-color: var(--sl-color-danger-600);
            }
            .selected-event {
                display: flex;
                align-items: center;
                justify-content: space-between;
                gap: var(--sl-spacing-small);
                padding: var(--sl-spacing-small) var(--sl-spacing-medium);
                background: var(--sl-color-primary-50);
                border: 1px solid var(--sl-color-primary-200);
                border-radius: var(--sl-input-border-radius-large);
            }
            .selected-event h4 {
                margin: 0;
            }
            .selected-event .text-muted {
                margin: 0;
                font-size: var(--sl-font-size-small);
            }
        `,
    ];

    public open(options: CopyEventDialogOptions): Promise<CopyEventSelection | null> {
        this.selectedEvent = null;
        this.additionalFields = [];
        this.additionalServices = [];
        this.selectedFieldNames = new Set();
        this.selectedServiceIds = new Set();
        this.formTimeZone = options.timeZone;
        const values: CopyFormValues = {source: '', begin: options.currentBegin, end: options.currentEnd};
        this.#form.api.update({ ...this.#form.api.options, defaultValues: values });
        this.#form.api.reset(values);
        this.preselectShortName = options.preselectShortName ?? '';
        this.isOpen = true;
        const promise = new Promise<CopyEventSelection | null>((resolve) => {
            this.resolve = resolve;
        });
        void this.updateComplete.then(() => void this.dialog?.show());
        return promise;
    }

    protected render(): TemplateResult {
        if (!this.isOpen) {
            return html``;
        }
        return html`
            <sl-dialog class="responsive-dialog" style="--alfio-dialog-max-width: 46rem" label=${t('admin.event-form.copy-from-previous')}
                       @sl-request-close=${this.onRequestClose} @sl-after-hide=${this.onAfterHide}>
                <form class="dialog-form" novalidate @submit=${this.onSubmit}>
                    ${taskContent(this.loadEventsTask, this.loadEventsTask.value ?? null,
                        t('admin.copy-event.load-failed'),
                        (data) => this.renderBody(data))}
                </form>
                <div slot="footer">
                    <sl-divider></sl-divider>
                    <div class="row" style="--alfio-row-cols: 3">
                        <sl-button variant="default" size="large" @click=${this.cancel}>${t('admin.common.cancel')}</sl-button>
                        <div></div>
                        <sl-button id="copy-event-confirm" variant="warning" size="large" @click=${this.onSubmit}>${t('admin.common.copy')}</sl-button>
                    </div>
                </div>
            </sl-dialog>
        `;
    }

    private renderBody(data: LoadedEvents): TemplateResult {
        const events = data.events;
        const submitted = this.#form.api.state.submissionAttempts > 0;
        return html`
            ${sectionCard({ icon: 'clipboard', title: t('admin.copy-event.source') }, html`
                ${when(this.selectedEvent == null, () => html`
                    ${this.#form.field({ name: 'source', validators: validateWith(requiredValue) }, (field) =>
                        validatedSelect({
                            state: field.state,
                            handleChange: (shortName: string) => {
                                field.handleChange(shortName);
                                const match = events.find((e) => e.shortName === shortName);
                                if (match != null) {
                                    void this.onEventSelected(match);
                                }
                            },
                            handleBlur: () => field.handleBlur(),
                        }, submitted, {
                            id: 'copy-event-source',
                            label: t('admin.copy-event.search'),
                            placeholder: t('admin.copy-event.search.placeholder'),
                        }, html`
                            ${repeat(events, (e) => e.shortName, (e) => html`
                                <sl-option value=${e.shortName}>
                                    ${e.displayName} (${e.shortName}) — <alfio-format-date date=${e.formattedBegin} time-zone=${e.timeZone}></alfio-format-date>
                                </sl-option>
                            `)}
                        `))}
                `, () => html`
                    <div class="selected-event">
                        <div>
                            <h4>${this.selectedEvent!.displayName}</h4>
                            <p class="text-muted">
                                <alfio-format-date date=${this.selectedEvent!.formattedBegin} end=${this.selectedEvent!.formattedEnd} time-zone=${this.selectedEvent!.timeZone}></alfio-format-date>
                            </p>
                        </div>
                        <sl-button variant="default" size="small" @click=${this.clearSelection}>
                            <sl-icon slot="prefix" name="x-circle"></sl-icon>
                            ${t('admin.common.change')}
                        </sl-button>
                    </div>
                `)}
            `)}
            ${sectionCard({ icon: 'calendar-range', title: t('admin.copy-event.dates') }, intervalFields({
                form: this.#form,
                zone: this.#interval,
                submitted,
                startName: 'begin',
                endName: 'end',
                startLabel: t('admin.event-form.begin'),
                endLabel: t('admin.event-detail.end'),
                startId: 'copy-event-begin',
                endId: 'copy-event-end',
                // the dates of a new event
                futureOnly: true,
            }))}
            ${when(this.additionalFields.length > 0, () => sectionCard({ icon: 'list-check', title: t('admin.copy-event.additional-fields') }, html`
                ${repeat(this.additionalFields, (f) => f.name, (f) => html`
                    <sl-checkbox ?checked=${this.selectedFieldNames.has(f.name)}
                                 @sl-change=${(e: Event) => this.toggleField(f.name, (e.target as SlCheckbox).checked)}>
                        ${f.name}
                    </sl-checkbox>
                `)}
            `))}
            ${when(this.additionalServices.length > 0, () => sectionCard({ icon: 'cart-plus', title: t('admin.copy-event.additional-options') }, html`
                ${repeat(this.additionalServices, (s) => s.id, (s) => html`
                    <sl-checkbox ?checked=${this.selectedServiceIds.has(s.id)}
                                 @sl-change=${(e: Event) => this.toggleService(s.id, (e.target as SlCheckbox).checked)}>
                        ${itemTitle(s)}
                    </sl-checkbox>
                `)}
            `))}
        `;
    }

    private async onEventSelected(event: EventStatistic): Promise<void> {
        this.selectedEvent = event;
        this.#form.api.setFieldValue('source', event.shortName);
        this.additionalFields = [];
        this.additionalServices = [];
        this.selectedFieldNames = new Set();
        this.selectedServiceIds = new Set();
        const [fields, services] = await Promise.all([
            fetchJson<AdditionalField[]>(`/admin/api/event/${event.shortName}/additional-field`),
            fetchJson<AdditionalItem[]>(`/admin/api/event/${event.id}/additional-services`),
        ]);
        this.additionalFields = fields;
        this.additionalServices = services;
        this.selectedFieldNames = new Set(fields.map((f) => f.name));
        this.selectedServiceIds = new Set(services.map((s) => s.id));
    }

    private clearSelection = (): void => {
        this.selectedEvent = null;
        this.#form.api.setFieldValue('source', '');
        this.additionalFields = [];
        this.additionalServices = [];
        this.selectedFieldNames = new Set();
        this.selectedServiceIds = new Set();
    };

    private toggleField(name: string, checked: boolean): void {
        const next = new Set(this.selectedFieldNames);
        if (checked) {
            next.add(name);
        } else {
            next.delete(name);
        }
        this.selectedFieldNames = next;
    }

    private toggleService(id: number, checked: boolean): void {
        const next = new Set(this.selectedServiceIds);
        if (checked) {
            next.add(id);
        } else {
            next.delete(id);
        }
        this.selectedServiceIds = next;
    }

    private onSubmit = async (e: Event): Promise<void> => {
        e.preventDefault();
        await submitValidated(this.#form.api);
    };

    /**
     * Called by the form once all the fields are valid
     */
    private closeWith(values: CopyFormValues): void {
        const source = this.selectedEvent;
        if (source == null) {
            return;
        }
        const selection: CopyEventSelection = {
            source,
            begin: values.begin,
            end: values.end,
            additionalFields: this.additionalFields.filter((f) => this.selectedFieldNames.has(f.name)),
            additionalServices: this.additionalServices.filter((s) => this.selectedServiceIds.has(s.id)),
        };
        const resolve = this.resolve;
        this.resolve = null;
        resolve?.(selection);
        void this.dialog?.hide();
    }

    private onRequestClose = (e: SlRequestCloseEvent): void => {
        if (e.detail.source === 'overlay') {
            e.preventDefault();
        }
    };

    private onAfterHide = (e: Event): void => {
        if (e.target !== e.currentTarget) {
            return;
        }
        this.isOpen = false;
        this.preselectShortName = '';
        this.selectedEvent = null;
        const resolve = this.resolve;
        this.resolve = null;
        resolve?.(null);
    };

    private cancel = (): void => {
        void this.dialog?.hide();
    };
}

declare global {
    interface HTMLElementTagNameMap {
        'alfio-copy-event-dialog': CopyEventDialog;
    }
}
