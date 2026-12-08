import {html, nothing, TemplateResult} from 'lit';
import type {ReactiveControllerHost} from 'lit';
import {repeat} from 'lit/directives/repeat.js';
import type {SlSelect} from '@shoelace-style/shoelace';
import {toDateTimeLocal, zonedIsoFromDateTimeLocal} from '../service/date-format.ts';
import {requiredValue, TextField, validatedInput, ValidatedFieldMeta} from './form-validation.ts';
import {t} from '../service/i18n';

/**
 * The date interval of a form: a start and an end datetime-local field bound to a TanStackFormController,
 * with the rules shared by every interval of the admin:
 *
 * - the values of the form stay wall-clock strings ("yyyy-MM-ddTHH:mm") in the reference time zone
 *   (the event's, the subscription's), exactly as before: saving and string comparison are unchanged;
 * - the end picker can't offer a date before the start (`min`), and a typed one fails validation;
 * - a time zone selector tells the user which zone they are typing in ({@link IntervalZone}): choosing
 *   another zone converts what is displayed, never the instant that is stored;
 * - optionally, an end still empty is proposed when the start is chosen (`defaultEnd`); an end the
 *   user has set is never changed behind their back — an interval turned invalid fails validation
 *   and is fixed by the user;
 * - optionally, a changed start must be in the future (`futureOnly`): a past value loaded from an
 *   existing item stays valid until the user touches it.
 *
 * Render the pair with {@link intervalFields}, creating one {@link IntervalZone} per interval.
 */

const COMPLETE_VALUE_PATTERN = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}/;

/**
 * A complete datetime-local value. The native input reports an empty value until the date is complete,
 * so anything else only occurs for values set from code.
 */
export function isCompleteDateTimeLocal(value: string): boolean {
    return COMPLETE_VALUE_PATTERN.test(value);
}

/**
 * Converts a wall-clock value from one IANA time zone to another, preserving the instant.
 * An empty or incomplete value, or an unknown zone, is returned unchanged.
 */
export function convertWallClock(value: string, fromZone: string, toZone: string): string {
    if (fromZone === toZone || !isCompleteDateTimeLocal(value)) {
        return value;
    }
    try {
        // some stored values carry seconds: the inputs and the conversion work on minutes
        const instant = zonedIsoFromDateTimeLocal(value.substring(0, 16), fromZone);
        if (instant == null) {
            return value;
        }
        return toDateTimeLocal(instant, toZone);
    } catch {
        // an invalid IANA zone id
        return value;
    }
}

/**
 * Moves a wall-clock value by the given amount of wall-clock milliseconds, ignoring time zones:
 * an event moved from Tuesday 19:00–21:00 to Wednesday stays 19:00–21:00 even across a DST change
 */
export function shiftWallClock(value: string, deltaMs: number): string {
    const shifted = new Date(Date.parse(`${value.substring(0, 16)}:00Z`) + deltaMs);
    const pad = (n: number) => String(n).padStart(2, '0');
    return `${shifted.getUTCFullYear()}-${pad(shifted.getUTCMonth() + 1)}-${pad(shifted.getUTCDate())}`
        + `T${pad(shifted.getUTCHours())}:${pad(shifted.getUTCMinutes())}`;
}

/**
 * The current time as a datetime-local value in the given zone
 */
export function nowInZone(zone: string): string {
    try {
        return toDateTimeLocal(new Date(), zone);
    } catch {
        return toDateTimeLocal(new Date(), 'UTC');
    }
}

export function browserTimeZone(): string {
    try {
        return Intl.DateTimeFormat().resolvedOptions().timeZone;
    } catch {
        return 'UTC';
    }
}

/**
 * The zone the user enters the dates in: the reference zone of the interval (default), the browser's, or UTC
 */
export type IntervalZoneChoice = 'reference' | 'browser' | 'utc';

interface ZoneOption {
    choice: IntervalZoneChoice;
    zone: string;
}

/**
 * The time zone lens of one interval: which zone the user is typing in. Flipping the selector converts
 * the displayed values to the new zone, keeping the instant; the form always stores values in the
 * reference zone. Changing the reference zone itself (e.g. the time zone field of the event) converts
 * nothing: the stored wall-clock values keep their meaning in the new zone.
 */
export class IntervalZone {

    #choice: IntervalZoneChoice = 'reference';

    constructor(private readonly host: ReactiveControllerHost,
                private readonly reference: () => string) {
    }

    get referenceZone(): string {
        const zone = this.reference();
        if (zone == null || zone === '') {
            return browserTimeZone();
        }
        return zone;
    }

    /**
     * The selector only appears when there is a real doubt to resolve: the browser's zone
     * differs from the reference zone. Admins whose browser is already in the zone of the
     * purchase context enter dates without it.
     */
    get selectorVisible(): boolean {
        return browserTimeZone() !== this.referenceZone;
    }

    /**
     * The zone the values are displayed and entered in
     */
    get zone(): string {
        if (!this.selectorVisible) {
            return this.referenceZone;
        }
        const options = this.options();
        const selected = options.find(option => option.choice === this.#choice);
        if (selected != null) {
            return selected.zone;
        }
        return this.referenceZone;
    }

    /**
     * From the stored (reference zone) value to the displayed one
     */
    toEntry(value: string): string {
        return convertWallClock(value, this.referenceZone, this.zone);
    }

    /**
     * From an entered value to the stored (reference zone) one
     */
    toReference(value: string): string {
        return convertWallClock(value, this.zone, this.referenceZone);
    }

    /**
     * The distinct zones the user can choose from: the reference zone first, then the browser's and UTC
     */
    options(): ZoneOption[] {
        const options: ZoneOption[] = [{choice: 'reference', zone: this.referenceZone}];
        const browser = browserTimeZone();
        if (!options.some(option => option.zone === browser)) {
            options.push({choice: 'browser', zone: browser});
        }
        if (!options.some(option => option.zone === 'UTC')) {
            options.push({choice: 'utc', zone: 'UTC'});
        }
        return options;
    }

    /**
     * The selector of the entry zone, or nothing when the browser is already in the reference zone
     */
    zoneSelect(className?: string): TemplateResult | typeof nothing {
        if (!this.selectorVisible) {
            return nothing;
        }
        const options = this.options();
        let selected = this.#choice;
        if (!options.some(option => option.choice === selected)) {
            // the chosen zone now coincides with the reference one
            selected = 'reference';
        }
        let classes = 'interval-zone';
        if (className != null) {
            classes += ` ${className}`;
        }
        return html`
            <sl-select class=${classes} label=${t('admin.interval.times-in')} hoist
                       .value=${selected}
                       @sl-change=${(e: Event) => {
                           this.#choice = String((e.target as SlSelect).value) as IntervalZoneChoice;
                           this.host.requestUpdate();
                       }}>
                ${repeat(options, (option) => option.choice, (option) => html`
                    <sl-option value=${option.choice}>${option.zone}</sl-option>
                `)}
            </sl-select>
        `;
    }
}

/* eslint-disable @typescript-eslint/no-explicit-any */
/**
 * The parts of TanStackFormController used here. Its generics depend on each form's values:
 * the call sites pass their controller as-is, and intervalFields() uses this minimal shape.
 */
interface IntervalFormController {
    field(config: any, render: (field: any) => unknown): unknown;
    api: {
        getFieldValue(name: any): unknown;
        setFieldValue(name: any, value: any): void;
    };
}

interface IntervalFieldApi {
    state: { value: unknown, meta: ValidatedFieldMeta & { isDirty: boolean } };
    handleChange(value: unknown): void;
    handleBlur(): void;
}
/* eslint-enable @typescript-eslint/no-explicit-any */

export interface IntervalFieldsOptions {
    /**
     * The TanStackFormController of the form (typed by each form: used through IntervalFormController)
     */
    form: unknown;
    zone: IntervalZone;
    // the form has been submitted at least once (formApi.state.submissionAttempts > 0)
    submitted: boolean;
    startName: string;
    endName: string;
    startLabel: string;
    endLabel: string;
    startId?: string;
    endId?: string;
    // also identify the inputs in tests
    startClassName?: string;
    endClassName?: string;
    startHelpText?: string;
    endHelpText?: string;
    // the end can be left empty ("until further notice")
    optionalEnd?: boolean;
    // a changed start must be in the future; an untouched value loaded from an existing item stays valid
    futureOnly?: boolean;
    // proposes an end while it is still empty, e.g. two hours after the chosen start.
    // An end the user has set is never touched: if the moved start makes it invalid, validation says so
    defaultEnd?: (start: string) => string;
    // additional rules of the call site, checked after the shared ones
    validateStart?: (value: string) => string | undefined;
    validateEnd?: (value: string) => string | undefined;
    // when it returns false, the fields are not validated (e.g. a section that is not being edited)
    appliesWhen?: () => boolean;
    // overrides the standard "end must be after the begin" message
    endAfterStartMessage?: string;
    // 'row' renders the fields and the zone selector in one .interval-row; 'bare' renders only the two
    // fields, for a custom layout that places the selector itself (see online-settings.ts)
    layout?: 'row' | 'bare';
}

/**
 * The two bound datetime-local fields of an interval, with the shared validators, and — with the
 * default 'row' layout — the time zone selector beside them
 */
export function intervalFields(options: IntervalFieldsOptions): TemplateResult {
    const form = options.form as IntervalFormController;
    const zone = options.zone;
    const applies = (): boolean => options.appliesWhen == null || options.appliesWhen();

    const startError = (value: unknown, field: IntervalFieldApi): string | undefined => {
        if (!applies()) {
            return undefined;
        }
        const missing = requiredValue(value);
        if (missing != null) {
            return missing;
        }
        if (options.futureOnly === true && field.state.meta.isDirty
            && String(value).substring(0, 16) <= nowInZone(zone.referenceZone)) {
            return t('admin.validation.future');
        }
        return options.validateStart?.(String(value));
    };

    const endError = (value: unknown): string | undefined => {
        if (!applies()) {
            return undefined;
        }
        const text = String(value ?? '').trim();
        if (text === '' && options.optionalEnd === true) {
            return undefined;
        }
        const missing = requiredValue(value);
        if (missing != null) {
            return missing;
        }
        const start = String(form.api.getFieldValue(options.startName) ?? '');
        // wall-clock values of the same zone compare as strings (to the minute: some values carry seconds)
        if (start !== '' && text.substring(0, 16) <= start.substring(0, 16)) {
            return options.endAfterStartMessage ?? t('admin.validation.end-after-begin');
        }
        return options.validateEnd?.(text);
    };

    /**
     * Proposes an end when it is still empty (defaultEnd). An end the user has set is never
     * changed silently: a start moved past it makes the end fail validation instead.
     */
    const proposeEnd = (newStart: string): void => {
        if (!isCompleteDateTimeLocal(newStart) || options.defaultEnd == null) {
            return;
        }
        const end = String(form.api.getFieldValue(options.endName) ?? '');
        if (end === '') {
            form.api.setFieldValue(options.endName, options.defaultEnd(newStart));
        }
    };

    const start = form.field({
        name: options.startName,
        validators: {
            onChange: ({value, fieldApi}: { value: unknown, fieldApi: IntervalFieldApi }) => startError(value, fieldApi),
            onSubmit: ({value, fieldApi}: { value: unknown, fieldApi: IntervalFieldApi }) => startError(value, fieldApi),
        },
    }, (field: IntervalFieldApi) => {
        let min: string | undefined;
        if (options.futureOnly === true) {
            min = nowInZone(zone.zone);
        }
        return validatedInput({
            state: {value: zone.toEntry(String(field.state.value ?? '')), meta: field.state.meta},
            handleChange: (entry: string) => {
                const newStart = zone.toReference(entry);
                field.handleChange(newStart);
                proposeEnd(newStart);
            },
            handleBlur: () => field.handleBlur(),
        } as TextField, options.submitted, {
            id: options.startId,
            className: options.startClassName,
            label: options.startLabel,
            type: 'datetime-local',
            min,
            helpText: options.startHelpText,
        });
    });

    const end = form.field({
        name: options.endName,
        validators: {
            onChange: ({value}: { value: unknown }) => endError(value),
            onSubmit: ({value}: { value: unknown }) => endError(value),
            onChangeListenTo: [options.startName],
        },
    }, (field: IntervalFieldApi) => {
        const startValue = String(form.api.getFieldValue(options.startName) ?? '');
        let min: string | undefined;
        if (isCompleteDateTimeLocal(startValue)) {
            min = zone.toEntry(startValue);
        }
        return validatedInput({
            state: {value: zone.toEntry(String(field.state.value ?? '')), meta: field.state.meta},
            handleChange: (entry: string) => field.handleChange(zone.toReference(entry)),
            handleBlur: () => field.handleBlur(),
        } as TextField, options.submitted, {
            id: options.endId,
            className: options.endClassName,
            label: options.endLabel,
            type: 'datetime-local',
            min,
            optional: options.optionalEnd,
            helpText: options.endHelpText,
        });
    });

    if (options.layout === 'bare') {
        return html`${start}${end}`;
    }
    if (!zone.selectorVisible) {
        return html`
            <div class="row">
                ${start}${end}
            </div>
        `;
    }
    return html`
        <div class="row custom interval-row">
            ${start}${end}${zone.zoneSelect()}
        </div>
    `;
}
