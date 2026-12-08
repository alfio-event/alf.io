import {css} from "lit";

export const base = css`
    :host {
        font-size: var(--sl-font-size-medium);
        line-height: 1.42857143;
        -webkit-font-smoothing: antialiased;
    }
`;

export const textColors = css`
    .text-success {
        color: var(--sl-color-success-600);
    }

    .text-muted {
        color: var(--sl-color-gray-600);
    }

    .text-danger {
        color: var(--sl-color-danger-600);
    }
`;

export const cardBgColors = css`
    sl-card.bg-primary::part(header) {
        background: var(--sl-color-primary-700);
        color: var(--sl-color-neutral-0);
    }

    sl-card.bg-primary {
        --border-color: var(--sl-color-primary-700);
    }

    sl-card.bg-default::part(header) {
        color: var(--sl-color-neutral-950);
        background-color: var(--sl-color-gray-100);
        border-color: var(--sl-color-gray-200);
    }
`

export const badges = css`
    sl-badge::part(base) {
        border: unset;
    }

    /* an icon before the label of a badge, e.g. rendered by statusBadge() (components/status-badge.ts) */
    sl-badge > sl-icon {
        margin-inline-end: var(--sl-spacing-3x-small);
    }
`;

export const spacing = css`
    .wMarginTop10px { margin-top: 10px; }

    .ms-1 {
        margin-left: var(--sl-spacing-2x-small);
    }
    .ms-2 {
        margin-left: var(--sl-spacing-x-small);
    }
    .mt-1 {
        margin-top: var(--sl-spacing-x-small);
    }
    .mt-2 {
        margin-top: var(--sl-spacing-small);
    }
    .mt-3 {
        margin-top: var(--sl-spacing-medium);
    }

    .p-1 {
        padding: var(--sl-spacing-2x-small);
    }

    .pt-1 {
        padding-top: var(--sl-spacing-2x-small);
    }
    .pt-1 {
        padding-top: var(--sl-spacing-x-small);
    }
    .pt-2 {
        padding-top: var(--sl-spacing-small);
    }
    .pt-3 {
        padding-top: var(--sl-spacing-medium);
    }
`;

export const textAlign = css`
    .text-center {
        text-align: center;
    }

    .text-start {
        text-align: start;
    }

    .text-end {
        text-align: end;
    }
`;

export const itemsList = css`
    .item {
        width: 100%;
        margin-bottom: 1rem;
    }
    .item [slot='header'] {
        display: flex;
        align-items: center;
        justify-content: space-between;
    }
    .item [slot='footer'] {
        display: flex;
        align-items: center;
        justify-content: end;
        gap: 1em;
    }

    .item [slot='footer'].multiple {
        justify-content: space-between;
    }

    .item [slot='footer'] > div.button-container {
        display: flex;
        align-items: center;
        justify-content: flex-end;
        gap: 1em;
    }

    .item .body {
        display: grid;
        row-gap: 0.5rem;
    }

    .item .body .info-container {
        display: grid;
        row-gap: 0.5rem;
    }

    .item .body .info-container .info {
        display: grid;
        grid-template-columns: 0.5fr 1.3fr;
        grid-auto-rows: auto;
        column-gap: 3rem;
    }


    @media only screen and (min-width: 768px) {
        .item > .body {
            grid-template-columns: 1fr 1.3fr;
            grid-auto-rows: auto;
            column-gap: 3rem;
        }
    }
`;

export const listGroup = css`
    .list-group {
        list-style: none;
        margin: 0;
        padding: 0;
        width: 100%;
    }

    .list-group .list-group-item {
        border-top: var(--sl-panel-border-width) solid var(--sl-panel-border-color);
        padding: 0.5em 0 0.5em 0;
    }

    .list-group .list-group-item:first-child {
        border-top: 0;
    }
`;

export const row = css`

    :host {
        --alfio-row-cols: 2;
        --alfio-custom-row-cols-layout: repeat(var(--alfio-row-cols), 1fr);
        --alfio-column-gap: 3rem;
    }

    .row {
        display: grid;
        row-gap: 0.5rem;
    }

    @media only screen and (min-width: 768px) {
        .row {
            grid-template-columns: repeat(var(--alfio-row-cols), 1fr);
            grid-auto-rows: auto;
            column-gap: 3rem;
        }

        .row.custom {
            grid-template-columns: var(--alfio-custom-row-cols-layout);
            column-gap: var(--alfio-column-gap);
        }

        /* a date interval: start, end, and the narrower "Times in" zone selector (see date-interval.ts) */
        .row.custom.interval-row {
            --alfio-custom-row-cols-layout: minmax(0, 1fr) minmax(0, 1fr) minmax(0, 13rem);
            column-gap: var(--sl-spacing-large);
        }
    }
`;

export const dialog = css`
    :host {
        --sl-z-index-dialog: 1031; // above the navbar (1000, main.css)
    }

    /* set --alfio-dialog-max-width on the dialog to change the maximum width */
    sl-dialog.responsive-dialog {
        --width: min(var(--alfio-dialog-max-width, 52rem), calc(100vw - (2 * var(--sl-spacing-large))));
    }

    .dialog-title {
        display: flex;
        align-items: flex-start;
        gap: var(--sl-spacing-small);
    }

    .dialog-title sl-icon {
        margin-top: var(--sl-spacing-2x-small);
        font-size: var(--sl-font-size-x-large);
        color: var(--sl-color-primary-600);
    }

    .dialog-title strong,
    .dialog-title small {
        display: block;
    }

    .dialog-title small {
        margin-top: var(--sl-spacing-2x-small);
        color: var(--sl-color-gray-500);
        font-size: var(--sl-font-size-small);
        font-weight: normal;
    }

    /* form split in .section-card blocks, each one introduced by a .dialog-section-header. Use with modernLayout */
    .dialog-form {
        --alfio-section-body-padding: var(--sl-spacing-medium);
    }

    .dialog-form .section-card {
        margin-bottom: 0;
    }

    .dialog-section-header {
        display: flex;
        align-items: center;
        gap: var(--sl-spacing-small);
        padding: var(--sl-spacing-small) var(--sl-spacing-medium);
        background: var(--sl-color-gray-50);
        border-bottom: 1px solid var(--sl-color-gray-200);
        color: var(--sl-color-gray-700);
        font-size: var(--sl-font-size-small);
        font-weight: 600;
        letter-spacing: 0.025em;
        text-transform: uppercase;
    }

    .dialog-section-header sl-icon {
        color: var(--sl-color-primary-600);
    }

    .dialog-section-header sl-badge {
        margin-inline-start: auto;
        letter-spacing: normal;
        text-transform: none;
    }

    /* placeholder shown while the dialog content is loading */
    .dialog-loading {
        display: grid;
        place-items: center;
        min-height: 8rem;
    }
`;

/* read-only "label: value" pairs, e.g. the details of a record shown in a dialog */
export const detailList = css`
    .detail-list {
        display: grid;
        grid-template-columns: minmax(8rem, max-content) 1fr;
        gap: var(--sl-spacing-x-small) var(--sl-spacing-large);
        margin: 0;
    }

    .detail-list dt {
        color: var(--sl-color-gray-600);
        font-size: var(--sl-font-size-small);
        font-weight: var(--sl-font-weight-semibold);
    }

    .detail-list dd {
        margin: 0;
        overflow-wrap: anywhere;
    }

    .detail-list .monospace {
        font-family: var(--sl-font-mono);
        font-size: var(--sl-font-size-small);
    }

    @media (max-width: 700px) {
        .detail-list {
            grid-template-columns: 1fr;
        }

        .detail-list dd {
            margin-bottom: var(--sl-spacing-x-small);
        }
    }
`;

export const form = css`
    sl-input::part(form-control-label),
    sl-textarea::part(form-control-label),
    sl-select::part(form-control-label){
        font-weight: bold;
    }

    sl-input, sl-textarea, sl-select {
        margin-top: 15px;
    }

    sl-input.error, sl-textarea.error, sl-select.error {
        --sl-input-border-color: var(--sl-color-danger-600);
        --sl-input-border-color-hover: var(--sl-color-danger-500);
        --sl-input-border-color-focus: var(--sl-color-danger-600);
        --sl-input-focus-ring-color: var(--sl-color-danger-200);
    }

    /* the validation message, shown as help text (see fieldError() in components/form-validation.ts) */
    sl-input.error::part(form-control-help-text),
    sl-textarea.error::part(form-control-help-text),
    sl-select.error::part(form-control-help-text) {
        color: var(--sl-color-danger-600);
    }

    .error-text {
        display: none;
    }

    /* input followed by a button acting on it, e.g. a select with a "Refresh" button */
    .input-with-action {
        display: flex;
        align-items: flex-end;
        gap: var(--sl-spacing-x-small);
    }

    .input-with-action > sl-input,
    .input-with-action > sl-select {
        flex: 1;
        min-width: 0;
    }

    sl-input.error .error-text, sl-textarea.error .error-text, sl-select.error .error-text {
        display: inline-block;
    }

    input[type="file"] {
        margin-top: var(--sl-spacing-2x-large);
        color: var(--sl-input-color);
    }

    input[type="file"]::file-selector-button {
        margin-right: 1rem;
        background-color: var(--sl-color-neutral-0);
        border-color: var(--sl-input-border-color);
        color: var(--sl-color-neutral-700);
        display: inline-flex;
        align-items: stretch;
        justify-content: center;
        width: 100%;
        border-style: solid;
        border-width: var(--sl-input-border-width);
        font-family: var(--sl-input-font-family);
        font-weight: var(--sl-font-weight-semibold);
        text-decoration: none;
        user-select: none;
        white-space: nowrap;
        vertical-align: middle;
        transition: var(--sl-transition-x-fast) background-color, var(--sl-transition-x-fast) color, var(--sl-transition-x-fast) border, var(--sl-transition-x-fast) box-shadow;
        cursor: pointer;
        padding: var(--sl-spacing-medium) var(--sl-spacing-large);
    }

    input[type="file"]::file-selector-button:hover {
        background-color: var(--sl-color-primary-50);
        border-color: var(--sl-color-primary-300);
        color: var(--sl-color-primary-700);
    }
`;


// imported minimal common css part from bootstrap
export const retroCompat = css`

    h1,h2,h3,h4,h5,h6,.h1,.h2,.h3,.h4,.h5,.h6 {
        font-family: inherit;
        font-weight: 700;
        line-height: 1.1;
        color: inherit
    }

    h1,.h1,h2,.h2,h3,.h3 {
        margin-top: 22px;
        margin-bottom: 11px
    }


    h4,.h4,h5,.h5,h6,.h6 {
        margin-top: 11px;
        margin-bottom: 11px
    }

    h1,.h1 { font-size: var(--sl-font-size-3x-large); }
    h2,.h2 { font-size: var(--sl-font-size-2x-large); }
    h3,.h3 { font-size: var(--sl-font-size-x-large); }
    h4,.h4 { font-size: var(--sl-font-size-large); }
    h5,.h5 { font-size: var(--sl-font-size-medium); }
    h6,.h6 { font-size: var(--sl-font-size-small); }

    small,.small { font-size: var(--sl-font-size-small); }

    a { color: var(--sl-color-primary-600); text-decoration: none }
    a:hover,a:focus { color: var(--sl-color-primary-800); text-decoration: underline }
    a:focus { outline: 5px auto -webkit-focus-ring-color; outline-offset: -2px }

    sl-switch {
        padding-bottom: 0.5rem;
        min-height: 3.5rem;
    }

    sl-switch::part(base) {
        display: flex;
        justify-content: space-between;
        flex-direction: row-reverse;
        gap: 0.5rem;
    }

    sl-switch::part(label) {
        margin-inline-start: 0;
    }

`;

export const modernTable = css`
    .table {
        width: 100%;
        max-width: 100%;
        border-collapse: collapse;
    }

    .table > thead > tr > th {
        padding: var(--sl-spacing-small) var(--sl-spacing-medium);
        line-height: 1.4;
        vertical-align: bottom;
        border-bottom: 2px solid var(--sl-color-gray-300);
        text-align: left;
        font-weight: 600;
        font-size: var(--sl-font-size-small);
        color: var(--sl-color-gray-700);
        text-transform: uppercase;
        letter-spacing: 0.025em;
        white-space: nowrap;
    }

    .table > tbody > tr {
        transition: background-color 0.15s ease;
    }

    .table > tbody > tr:hover {
        background-color: var(--sl-color-primary-50);
    }

    .table > tbody > tr > td {
        padding: var(--sl-spacing-small) var(--sl-spacing-medium);
        line-height: 1.4;
        vertical-align: middle;
        border-top: 1px solid var(--sl-color-gray-200);
    }

    .table-striped > tbody > tr:nth-of-type(odd) {
        background-color: var(--sl-color-gray-50);
    }

    .table-striped > tbody > tr:nth-of-type(odd):hover {
        background-color: var(--sl-color-primary-50);
    }

    .table-responsive {
        /* the containing block of absolutely positioned content (e.g. .sr-only labels), which then scrolls with the table instead of widening the page */
        position: relative;
        width: 100%;
        overflow-x: auto;
        /* the tables adapt to the width they get (.hide-small in reservationTable), not to the window's */
        container: table / inline-size;
    }

    .actions-cell {
        display: flex;
        flex-wrap: wrap;
        gap: var(--sl-spacing-2x-small);
        justify-content: flex-end;
    }

    /* a list table on a phone: each row becomes a block of "label  value" lines, one per cell. Add .table-stacked
       to the table and data-label (the column title) to each cell; a cell without data-label (the identifier, the
       actions) spans the row without a label. Columns hidden by .hide-small are shown again, one below the other.
       A table with sortable headers (sortableHeader(), service/table-sort.ts) adds .table-sortable: its headers
       become a row of sort buttons above the rows */
    @media (max-width: 640px) {
        .table-stacked,
        .table-stacked > tbody,
        .table.table-stacked > tbody > tr,
        .table.table-stacked > tbody > tr > td {
            display: block;
            width: 100%;
            box-sizing: border-box;
        }

        /* the column titles stay for screen readers */
        .table-stacked > thead {
            position: absolute;
            width: 1px;
            height: 1px;
            overflow: hidden;
            clip: rect(0, 0, 0, 0);
        }

        .table-stacked.table-sortable > thead {
            position: static;
            display: block;
            width: auto;
            height: auto;
            overflow: visible;
            clip: auto;
        }

        .table-stacked.table-sortable > thead > tr {
            display: flex;
            flex-wrap: wrap;
            align-items: baseline;
            gap: var(--sl-spacing-2x-small) var(--sl-spacing-medium);
            padding: var(--sl-spacing-x-small) var(--sl-spacing-small);
            border-bottom: 2px solid var(--sl-color-gray-300);
        }

        .table-stacked.table-sortable > thead > tr::before {
            content: 'Sort by';
            font-size: var(--sl-font-size-small);
            color: var(--sl-color-gray-600);
        }

        .table-stacked.table-sortable > thead > tr > th {
            padding: 0;
            border: none;
        }

        .table-stacked.table-sortable > thead > tr > th:not(.sortable-header) {
            display: none;
        }

        .table-stacked.table-sortable > thead > tr > th.sortable-header {
            display: block;
        }

        .table.table-stacked > tbody > tr {
            padding: var(--sl-spacing-small);
            border-top: 1px solid var(--sl-color-gray-200);
        }

        .table.table-stacked > tbody > tr > td {
            position: relative;
            min-width: 0;
            padding: var(--sl-spacing-3x-small) 0;
            border-top: none;
            text-align: left;
            white-space: normal;
            overflow-wrap: anywhere;
        }

        .table.table-stacked > tbody > tr > td[data-label] {
            padding-left: calc(var(--alfio-stacked-label-width, 7.5rem) + var(--sl-spacing-small));
        }

        .table.table-stacked > tbody > tr > td[data-label]::before {
            content: attr(data-label);
            position: absolute;
            left: 0;
            width: var(--alfio-stacked-label-width, 7.5rem);
            font-family: var(--sl-font-sans);
            font-size: var(--sl-font-size-small);
            font-weight: var(--sl-font-weight-normal);
            color: var(--sl-color-gray-600);
            overflow-wrap: normal;
        }

        /* a small cell (e.g. a status icon) shown in front of the next cell, on the same line */
        .table.table-stacked > tbody > tr > td.stacked-inline {
            float: left;
            width: auto;
            padding-right: var(--sl-spacing-x-small);
        }

        .table.table-stacked > tbody > tr > td.hide-small {
            display: block;
        }

        .table.table-stacked > tbody > tr > td.actions-cell {
            display: flex;
            justify-content: flex-start;
            padding-top: var(--sl-spacing-x-small);
        }

        .table.table-stacked > tbody > tr > td > .actions-cell {
            justify-content: flex-start;
            padding-top: var(--sl-spacing-2x-small);
        }
    }

    /* content for screen readers only, e.g. the header of a column without a visible title */
    .sr-only {
        position: absolute;
        clip: rect(0, 0, 0, 0);
        width: 1px;
        height: 1px;
        padding: 0;
        margin: -1px;
        overflow: hidden;
        word-wrap: normal;
        border: 0;
    }

    /* destructive entries of the row actions menu */
    sl-menu-item.danger::part(base) {
        color: var(--sl-color-danger-600);
    }

    .username-link {
        color: var(--sl-color-primary-600);
        text-decoration: none;
        font-weight: 500;
    }

    .username-link:hover {
        color: var(--sl-color-primary-700);
        text-decoration: underline;
    }
`;

export const modernLayout = css`
    :host {
        --alfio-page-top-margin: 2rem;
    }

    /* externalLink() (components/external-link.ts) */
    .external-link {
        color: var(--sl-color-primary-600);
        text-decoration: none;
        overflow-wrap: anywhere;
    }

    .external-link:hover {
        color: var(--sl-color-primary-800);
        text-decoration: underline;
    }

    .external-link:focus-visible {
        outline: var(--sl-focus-ring);
        outline-offset: var(--sl-focus-ring-offset);
        border-radius: var(--sl-border-radius-small);
    }

    .external-link sl-icon {
        margin-inline-start: 0.2em;
        font-size: 0.8em;
        vertical-align: baseline;
    }

    /* setupGuide() (components/setup-guide.ts) */
    .setup-guide {
        margin-bottom: var(--sl-spacing-medium);
    }

    .setup-guide::part(base) {
        background-color: var(--sl-color-gray-50);
    }

    .setup-guide::part(header) {
        padding: var(--sl-spacing-x-small) var(--sl-spacing-medium);
    }

    .setup-guide::part(content) {
        padding: 0 var(--sl-spacing-medium) var(--sl-spacing-small);
    }

    .setup-guide::part(summary) {
        font-size: var(--sl-font-size-small);
        font-weight: var(--sl-font-weight-semibold);
    }

    .setup-guide ol {
        margin: 0;
        padding-inline-start: var(--sl-spacing-large);
        font-size: var(--sl-font-size-small);
    }

    .setup-guide li + li {
        margin-top: var(--sl-spacing-x-small);
    }

    .first-element {
        margin-top: var(--alfio-page-top-margin);
    }

    .page-title-row {
        display: flex;
        align-items: baseline;
        gap: var(--sl-spacing-medium);
        margin-top: var(--alfio-page-top-margin);
        margin-bottom: 0.5rem;
    }

    .page-title-row h1 {
        margin-top: 0;
        margin-bottom: 0;
        font-size: var(--sl-font-size-2x-large);
        font-weight: var(--sl-font-weight-bold);
        line-height: var(--sl-line-height-dense);
    }

    .page-title-row.secondary h1 {
        font-size: var(--sl-font-size-2x-large);
        font-weight: var(--sl-font-weight-normal);
    }

    /* on a phone the page keeps its space for the content: smaller title and margins, thinner card padding */
    @media (max-width: 700px) {
        :host {
            --alfio-page-top-margin: var(--sl-spacing-medium);
        }

        .page-title-row h1,
        .page-title-row.secondary h1 {
            font-size: var(--sl-font-size-x-large);
        }

        .page-separator {
            margin-bottom: var(--sl-spacing-medium);
        }

        .section-body {
            padding: min(var(--alfio-section-body-padding, var(--sl-spacing-small)), var(--sl-spacing-small));
        }
    }

    /* one sentence below the title, explaining what the page is for */
    .page-description {
        margin: 0 0 var(--sl-spacing-medium);
    }

    /* centered below the full-width navbar; next to the event menu it fills the page's column */
    .container {
        width: 100%;
        max-width: var(--alfio-page-width, 1170px);
        margin-inline: auto;
    }

    /* vertical stack of form controls, spaced by the gap instead of the controls' top margin */
    .form-stack {
        display: grid;
        gap: var(--sl-spacing-medium);
    }

    .form-stack sl-input,
    .form-stack sl-select,
    .form-stack sl-textarea {
        margin-top: 0;
    }

    .page-separator {
        border: none;
        border-top: 1px solid var(--sl-color-gray-300);
        margin: 0 0 1.5rem;
    }

    /* spinner shown by taskContent() on first load */
    .loading {
        display: grid;
        place-items: center;
        min-height: 12rem;
    }

    /* search field rendered by ListSearchController */
    .list-search {
        flex: 1 1 20rem;
        margin-top: 0;
    }

    .filter-toolbar {
        display: flex;
        flex-wrap: wrap;
        align-items: end;
        gap: var(--sl-spacing-medium);
        padding: var(--sl-spacing-small) var(--sl-spacing-medium);
        background: var(--sl-color-gray-50);
        border: 1px solid var(--sl-color-gray-200);
        border-radius: var(--sl-input-border-radius);
        margin-bottom: var(--sl-spacing-medium);
    }

    /* a toolbar without filters: only its buttons, at the right, without the band around them */
    .filter-toolbar.actions-only {
        justify-content: flex-end;
        padding: 0;
        background: none;
        border: none;
    }

    .filter-left {
        display: flex;
        flex-wrap: wrap;
        align-items: flex-end;
        gap: var(--sl-spacing-medium);
        flex: 1;
    }

    .filter-right {
        display: flex;
        flex-wrap: wrap;
        gap: var(--sl-spacing-x-small);
    }

    .filter-select {
        margin-top: 0 !important;
        width: auto;
        flex-grow: 1;
        --sl-input-border-color: var(--sl-color-gray-300);
    }

    /* rendered by organizationFilter() */
    .organization-filter {
        flex: 0 1 24rem;
    }

    .filter-select::part(form-control) {
        padding-inline-end: 30px;
    }

    .filter-select::part(display-icon) {
        color: var(--sl-color-gray-600);
        margin-inline-end: 2px;
    }

    .filter-clear-btn {
        margin-bottom: 1px;
    }

    .section-card {
        background: var(--sl-color-neutral-5);
        border: 1px solid var(--sl-color-gray-200);
        border-radius: var(--sl-input-border-radius-large);
        margin-bottom: var(--sl-spacing-medium);
        overflow: hidden;
    }

    /* on a narrow screen the header actions move below the title, instead of overflowing */
    .section-header {
        display: flex;
        flex-wrap: wrap;
        align-items: center;
        gap: var(--sl-spacing-small);
        padding: var(--sl-spacing-medium);
        background: var(--sl-color-gray-50);
        border-bottom: 1px solid var(--sl-color-gray-200);
    }

    .section-header h3 {
        margin-top: 0;
        margin-bottom: 0;
        font-size: var(--sl-font-size-large);
    }

    /* form controls whose label is kept for screen readers only (e.g. the column header already describes them) */
    .label-hidden::part(form-control-label) {
        position: absolute;
        width: 1px;
        height: 1px;
        overflow: hidden;
        clip: rect(0 0 0 0);
        white-space: nowrap;
    }

    .section-header > sl-icon {
        color: var(--sl-color-primary-600);
    }

    /* buttons on the right side of the header, rendered by sectionCard() */
    .section-actions {
        display: flex;
        flex-wrap: wrap;
        gap: var(--sl-spacing-x-small);
        margin-inline-start: auto;
    }

    /* .section-card highlighting settings that must be changed with care */
    .section-card.danger-zone {
        border-color: var(--sl-color-danger-300);
    }

    .section-card.danger-zone .section-header {
        background: var(--sl-color-danger-50);
        border-bottom-color: var(--sl-color-danger-200);
    }

    .section-card.danger-zone .section-header > sl-icon {
        color: var(--sl-color-danger-600);
    }

    .section-body {
        padding: var(--alfio-section-body-padding, var(--sl-spacing-small));
    }

    /* sl-button that adds one more .section-card to a form: an empty, dashed card where the new one will appear */
    .section-card-add {
        display: block;
        margin-bottom: var(--sl-spacing-medium);
    }

    .section-card-add::part(base) {
        width: 100%;
        border: 1px dashed var(--sl-color-gray-400);
        border-radius: var(--sl-input-border-radius-large);
        background: transparent;
        color: var(--sl-color-primary-600);
    }

    .section-card-add::part(base):hover {
        border-color: var(--sl-color-primary-600);
        background: var(--sl-color-primary-50);
        color: var(--sl-color-primary-700);
    }

    .empty-state {
        display: flex;
        flex-direction: column;
        align-items: center;
        justify-content: center;
        padding: var(--sl-spacing-large) var(--sl-spacing-medium);
        color: var(--sl-color-gray-500);
        text-align: center;
    }

    .empty-state sl-icon {
        font-size: var(--sl-font-size-4x-large);
        margin-bottom: var(--sl-spacing-small);
        color: var(--sl-color-gray-300);
    }

    .featured-card {
        background: var(--sl-color-primary-50);
        border: 1px solid var(--sl-color-primary-200);
        border-radius: var(--sl-input-border-radius-large);
        padding: var(--sl-spacing-medium);
        margin-bottom: var(--sl-spacing-medium);
    }

    .featured-card h1,
    .featured-card h2 {
        font-size: var(--sl-font-size-large);
        margin-top: 0;
        margin-bottom: var(--sl-spacing-2x-small);
    }

    .featured-card small {
        display: block;
        margin-bottom: var(--sl-spacing-medium);
    }

    .secret-display {
        display: flex;
        align-items: center;
        gap: var(--sl-spacing-small);
        background: var(--sl-color-neutral-5);
        border: 1px solid var(--sl-color-gray-300);
        border-radius: var(--sl-input-border-radius);
        padding: var(--sl-spacing-small) var(--sl-spacing-medium);
        font-family: var(--sl-font-mono);
        font-size: var(--sl-font-size-small);
        word-break: break-all;
        min-height: 44px;
    }

    .api-key-actions {
        display: flex;
        gap: var(--sl-spacing-small);
        margin-top: var(--sl-spacing-medium);
    }

    .credentials-card {
        display: grid;
        gap: var(--sl-spacing-small);
    }

    .credentials-card .cred-row {
        display: flex;
        justify-content: space-between;
        padding: var(--sl-spacing-2x-small) 0;
        border-bottom: 1px solid var(--sl-color-gray-200);
    }

    .credentials-card .cred-label {
        font-weight: 600;
        color: var(--sl-color-gray-600);
    }

    .credentials-card .cred-value {
        font-family: var(--sl-font-mono) monospace;
        font-size: var(--sl-font-size-small);
        word-break: break-all;
    }

    .credentials-card .qr-wrapper img {
        display: block;
        margin: var(--sl-spacing-medium) auto 0;
        max-width: 200px;
        border: 1px solid var(--sl-color-gray-200);
        border-radius: var(--sl-input-border-radius);
        padding: var(--sl-spacing-2x-small);
        background: var(--sl-color-neutral-5);
    }

    .confirm-dialog-body p {
        margin: 0 0 var(--sl-spacing-small);
    }

    .confirm-dialog-body strong {
        color: var(--sl-color-danger-600);
    }

    /* specification of a file to upload (e.g. CSV columns) */
    .bulk-specs {
        background: var(--sl-color-gray-50);
        border: 1px solid var(--sl-color-gray-200);
        border-radius: var(--sl-input-border-radius);
        padding: var(--sl-spacing-medium);
        /* lets the pre scroll instead of widening the grid column */
        min-width: 0;
    }

    .bulk-specs pre {
        background: var(--sl-color-neutral-5);
        border: 1px solid var(--sl-color-gray-300);
        border-radius: var(--sl-input-border-radius);
        padding: var(--sl-spacing-small) var(--sl-spacing-medium);
        font-size: var(--sl-font-size-small);
        margin-top: var(--sl-spacing-small);
        margin-bottom: 0;
        overflow-x: auto;
    }
`;

/**
 * Layout of a long creation form (event, subscription): a narrow sticky section index beside the
 * form on desktop, a compact "Jump to section" select on mobile, and the form split in
 * .form-section groups, each introduced by an h2. Render the index with <alfio-section-nav>
 * (components/section-nav.ts) as a child of .creation-layout, beside the .creation-content column.
 * The sticky offset and scroll-margin (7rem) clear the fixed admin header.
 */
export const creationLayout = css`
    .creation-layout {
        display: grid;
        grid-template-columns: 12rem minmax(0, 1fr);
        gap: var(--sl-spacing-x-large);
        align-items: start;
    }

    .section-nav {
        position: sticky;
        top: 7rem;
        display: grid;
        gap: var(--sl-spacing-2x-small);
    }

    .section-nav a {
        padding: var(--sl-spacing-small) var(--sl-spacing-medium);
        border-radius: var(--sl-border-radius-medium);
        color: var(--sl-color-neutral-600);
        text-decoration: none;
        font-weight: var(--sl-font-weight-semibold);
    }

    .section-nav a[aria-current="location"] {
        background: var(--sl-color-primary-50);
        color: var(--sl-color-primary-700);
    }

    .section-nav a:focus-visible {
        outline: var(--sl-focus-ring);
    }

    .mobile-section-nav { display: none; }

    /* always the last column: the index renders nothing when there are no sections (e.g. nothing matches a search) */
    .creation-content { min-width: 0; grid-column: -2 / -1; }

    .form-section { scroll-margin-top: 7rem; }
    .form-section:focus { outline: none; }

    .form-section > h2 {
        font-size: var(--sl-font-size-large);
        margin: 0 0 var(--sl-spacing-medium);
    }

    .form-section + .form-section { margin-top: var(--sl-spacing-2x-large); }

    @media (max-width: 900px) {
        .creation-layout { grid-template-columns: minmax(0, 1fr); gap: var(--sl-spacing-medium); }
        .section-nav { display: none; }
        .mobile-section-nav { display: block; }
        .page-title-row { flex-wrap: wrap; }
        .row { grid-template-columns: minmax(0, 1fr); }
        .footer .row { grid-template-columns: 1fr 1fr; column-gap: var(--sl-spacing-medium); }
        .footer .row > div { display: none; }
    }
`;

/* layout for list pages hosted in the event/subscription detail (next to the event menu). Use with modernLayout */
export const purchaseContextListPage = css`
    :host {
        display: block;
    }

    .page-title-row {
        margin-top: calc(var(--alfio-page-top-margin) + var(--sl-spacing-small));
    }

    .page-title-row h1 i {
        font-style: italic;
    }

    .filter-toolbar {
        align-items: center;
        margin-bottom: var(--sl-spacing-large);
    }

    .filter-left,
    .filter-right {
        align-items: center;
    }


    @media (max-width: 700px) {
        .section-body {
            padding: var(--sl-spacing-x-small);
        }
    }
`;

/* sl-tab-group splitting a list page in sections, each tab with an icon and a counter. Use with modernLayout */
export const listTabs = css`
    .list-tabs {
        margin-top: 0;
    }
    .list-tabs::part(nav) {
        border-bottom-color: var(--sl-color-gray-300);
    }
    .tab-label {
        display: inline-flex;
        align-items: center;
        gap: var(--sl-spacing-2x-small);
    }
    .tab-label sl-badge {
        margin-inline-start: var(--sl-spacing-2x-small);
    }
    .list-tabs .section-card {
        border: 0;
        border-radius: 0;
        margin: 0;
        overflow: visible;
    }
    .list-tabs .section-body {
        padding: 0;
    }
`;

/* common cells of reservation tables. Use with modernTable */
export const reservationTable = css`
    .table-responsive {
        margin: 0;
        width: 100%;
    }

    .table > thead > tr > th,
    .table > tbody > tr > td {
        padding: var(--sl-spacing-small);
    }

    .reservation-id {
        font-family: var(--sl-font-mono);
        font-size: var(--sl-font-size-small);
    }

    .reservation-id a {
        color: var(--sl-color-primary-600);
        text-decoration: none;
        font-weight: var(--sl-font-weight-normal);
    }

    .reservation-id a:hover {
        color: var(--sl-color-primary-700);
        text-decoration: underline;
    }

    .email {
        min-width: 16rem;
        white-space: nowrap;
    }

    .amount,
    .timestamp {
        white-space: nowrap;
    }

    .amount {
        font-weight: var(--sl-font-weight-semibold);
        text-align: right;
    }

    .actions-cell {
        justify-content: flex-end;
    }

    @media (max-width: 700px) {
        .hide-small {
            display: none;
        }
    }

    /* the secondary columns also go when the table itself is narrow, e.g. next to the event menu on a tablet.
       Without container queries (Safari < 16) the table scrolls horizontally instead */
    @supports (container-type: inline-size) {
        @container table (max-width: 940px) {
            .hide-small {
                display: none;
            }
        }
    }
`;

/* single choice rendered by choiceCards() (components/choice-cards.ts) */
export const choiceCards = css`
    /* legend, cards and the panel of the selected card form one group */
    .choice-cards {
        display: grid;
        /* without it, the grid column grows with the content of the panel, e.g. a row of inputs */
        grid-template-columns: minmax(0, 1fr);
        gap: var(--sl-spacing-small);
        margin: 0;
        padding: 0;
        border: 0;
        min-width: 0;
    }

    .choice-cards legend {
        padding: 0;
        margin-bottom: var(--sl-spacing-x-small);
        color: var(--sl-input-label-color);
        font-size: var(--sl-input-label-font-size-medium);
        font-weight: bold;
    }

    .choice-cards-grid {
        display: grid;
        grid-template-columns: repeat(auto-fit, minmax(min(100%, 14rem), 1fr));
        gap: var(--sl-spacing-small);
    }

    .choice-card {
        position: relative;
        display: flex;
        align-items: flex-start;
        gap: var(--sl-spacing-small);
        padding: var(--sl-spacing-small) var(--sl-spacing-medium);
        background: var(--sl-color-neutral-0);
        border: 1px solid var(--sl-color-gray-300);
        border-radius: var(--sl-input-border-radius-large);
        cursor: pointer;
        transition: border-color var(--sl-transition-fast), background-color var(--sl-transition-fast);
    }

    .choice-card:hover {
        border-color: var(--sl-color-primary-300);
    }

    /* the radio stays focusable and readable by screen readers, the card shows its state */
    .choice-card input {
        position: absolute;
        opacity: 0;
        width: 1px;
        height: 1px;
        margin: 0;
        pointer-events: none;
    }

    .choice-card:has(input:focus-visible) {
        outline: var(--sl-focus-ring);
        outline-offset: var(--sl-focus-ring-offset);
    }

    /* Safari < 15.4 has no :has(): shows the ring on mouse focus too */
    @supports not selector(:has(*)) {
        .choice-card:focus-within {
            outline: var(--sl-focus-ring);
            outline-offset: var(--sl-focus-ring-offset);
        }
    }

    /* a class, not :has(input:checked), which Safari < 15.4 does not support */
    .choice-card.selected {
        border-color: var(--sl-color-primary-600);
        background: var(--sl-color-primary-50);
        box-shadow: inset 0 0 0 1px var(--sl-color-primary-600);
    }

    /* a plain icon: only the selected card is colored */
    .choice-card-icon {
        display: inline-flex;
        flex: none;
        margin-top: var(--sl-spacing-2x-small);
        color: var(--sl-color-gray-500);
        font-size: var(--sl-font-size-large);
        transition: color var(--sl-transition-fast);
    }

    .choice-card.selected .choice-card-icon {
        color: var(--sl-color-primary-600);
    }

    .choice-card-text {
        display: grid;
        gap: var(--sl-spacing-2x-small);
        /* leaves room for the check mark */
        padding-inline-end: var(--sl-spacing-large);
    }

    .choice-card-title {
        font-weight: var(--sl-font-weight-semibold);
        color: var(--sl-color-gray-900);
    }

    .choice-card-description {
        color: var(--sl-color-gray-600);
        font-size: var(--sl-font-size-small);
        line-height: var(--sl-line-height-dense);
    }

    .choice-card-check {
        position: absolute;
        top: var(--sl-spacing-small);
        right: var(--sl-spacing-small);
        color: var(--sl-color-primary-600);
        opacity: 0;
        transform: scale(0.6);
        transition: opacity var(--sl-transition-fast), transform var(--sl-transition-fast);
    }

    .choice-card.selected .choice-card-check {
        opacity: 1;
        transform: scale(1);
    }

    /* inputs of the selected choice, right below the cards: the tint sets them apart and makes the inputs stand out */
    .choice-panel {
        display: grid;
        gap: var(--sl-spacing-medium);
        padding: var(--sl-spacing-medium) var(--sl-spacing-large);
        background: var(--sl-color-gray-50);
        border-radius: var(--sl-input-border-radius-large);
    }

    .choice-panel sl-input,
    .choice-panel sl-select {
        margin-top: 0;
        --sl-input-border-color: var(--sl-color-gray-400);
    }

    .choice-panel sl-switch {
        min-height: 0;
        padding-bottom: 0;
    }

    /* the panel is narrower than the page: the columns may shrink below the width of their inputs, with a smaller gap */
    @media only screen and (min-width: 768px) {
        .choice-panel .row:not(.custom) {
            grid-template-columns: repeat(var(--alfio-row-cols), minmax(0, 1fr));
            column-gap: var(--sl-spacing-medium);
        }
    }

    .choice-panel .bulk-specs,
    .choice-panel alfio-file-upload {
        background: var(--sl-color-neutral-0);
        border-radius: var(--sl-input-border-radius);
    }

    .choice-panel .bulk-specs p {
        margin-top: 0;
    }
`;

/* CSV import in two steps, rendered by csvImport() (components/csv-import.ts). Use with modernLayout */
export const csvImport = css`
    .import-steps {
        display: grid;
        grid-template-columns: repeat(auto-fit, minmax(min(100%, 20rem), 1fr));
        gap: var(--sl-spacing-large);
    }

    .import-step {
        display: grid;
        grid-template-rows: auto 1fr;
        gap: var(--sl-spacing-medium);
        margin: 0;
        padding: var(--sl-spacing-large);
        border-radius: var(--sl-input-border-radius-large);
    }

    .import-step.upload {
        /* the alerts go below the drop zone */
        grid-template-rows: auto;
        align-content: start;
        border: 1px solid var(--sl-color-gray-200);
        background: var(--sl-color-neutral-0);
    }

    /* centered like the content of the drop zone next to it */
    .template-download {
        display: flex;
        flex-direction: column;
        align-items: center;
        justify-content: center;
        gap: var(--sl-spacing-medium);
        text-align: center;
    }

    .template-download > sl-icon {
        font-size: var(--sl-font-size-4x-large);
        color: var(--sl-color-primary-600);
    }

    .import-step h4 {
        display: flex;
        align-items: center;
        gap: var(--sl-spacing-small);
        margin: 0;
    }

    .import-step p {
        margin: 0;
    }

    .step-number {
        display: inline-flex;
        align-items: center;
        justify-content: center;
        flex: none;
        width: var(--sl-spacing-x-large);
        height: var(--sl-spacing-x-large);
        border-radius: var(--sl-border-radius-circle);
        background: var(--sl-color-primary-600);
        color: var(--sl-color-neutral-0);
        font-size: var(--sl-font-size-small);
    }

    .file-specs {
        display: block;
    }

    .file-specs .bulk-specs p {
        margin: 0 0 var(--sl-spacing-x-small);
    }
`;

/* additional fields of an attendee, rendered by attendeeFields() (components/attendee-fields.ts) */
export const attendeeFields = css`
    .attendee-fields {
        display: grid;
        grid-template-columns: repeat(auto-fill, minmax(min(100%, 14rem), 1fr));
        gap: var(--sl-spacing-small) var(--sl-spacing-small);
    }

    .attendee-fields sl-input,
    .attendee-fields sl-select,
    .attendee-fields sl-textarea {
        margin-top: 0;
    }

    .attendee-fields .wide {
        grid-column: 1 / -1;
    }

    .attendee-fields fieldset {
        display: flex;
        flex-wrap: wrap;
        gap: var(--sl-spacing-2x-small) var(--sl-spacing-large);
        margin: 0;
        padding: 0;
        border: 0;
        min-width: 0;
    }

    .attendee-fields legend {
        width: 100%;
        margin-bottom: var(--sl-spacing-3x-small);
        padding: 0;
        font-weight: bold;
        font-size: var(--sl-input-label-font-size-medium);
    }
`;

/* headers rendered by sortableHeader() (service/table-sort.ts). Use with modernTable */
export const sortableTable = css`
    .sort-button {
        display: inline-flex;
        align-items: center;
        gap: var(--sl-spacing-2x-small);
        padding: 0;
        border: none;
        background: none;
        color: inherit;
        font: inherit;
        letter-spacing: inherit;
        text-transform: inherit;
        cursor: pointer;
        user-select: none;
    }

    .sort-button:hover,
    .sortable-header[aria-sort="ascending"] .sort-button,
    .sortable-header[aria-sort="descending"] .sort-button {
        color: var(--sl-color-primary-600);
    }

    .sort-button:focus-visible {
        outline: var(--sl-focus-ring);
        outline-offset: var(--sl-focus-ring-offset);
        border-radius: var(--sl-border-radius-small);
    }
`;

export const cardList = css`
    :host {
        display: block;
        margin-block: var(--sl-spacing-large);
        color: var(--sl-color-neutral-900);
    }

    *, *::before, *::after {
        box-sizing: border-box;
    }

    sl-card {
        width: 100%;
    }

    sl-card::part(base) {
        overflow: hidden;
        border-color: var(--sl-color-gray-200);
        border-radius: var(--sl-border-radius-large);
        box-shadow: var(--sl-shadow-x-small);
    }

    sl-card::part(header),
    sl-card::part(footer) {
        padding: var(--sl-spacing-medium) var(--sl-spacing-large);
        border-color: var(--sl-color-gray-200);
    }

    sl-card::part(body) {
        padding: 0;
    }

    .card-header {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: var(--sl-spacing-medium);
    }

    .card-header h2 {
        margin: 0;
        font-size: var(--sl-font-size-large);
        font-weight: var(--sl-font-weight-semibold);
    }

    .event-row {
        display: grid;
        grid-template-columns: auto minmax(0, 1fr);
        gap: var(--sl-spacing-medium);
        padding: var(--sl-spacing-large);
        color: inherit;
        text-decoration: none;
        transition: background-color var(--sl-transition-fast);
    }

    .event-row:hover {
        background: var(--sl-color-primary-50);
    }

    .event-row:focus-visible {
        outline: var(--sl-focus-ring-width) solid var(--sl-focus-ring-color);
        outline-offset: calc(-1 * var(--sl-focus-ring-width));
    }

    .event-row + .event-row {
        border-top: 1px solid var(--sl-color-gray-200);
    }

    .event-logo {
        display: grid;
        place-items: center;
        width: 44px;
        height: 44px;
        border-radius: var(--sl-border-radius-medium);
        overflow: hidden;
    }

    .event-logo.placeholder {
        color: var(--sl-color-gray-400);
        background: var(--sl-color-gray-50);
        border: 1px solid var(--sl-color-gray-200);
        font-size: var(--sl-font-size-large);
    }

    .event-logo img {
        display: block;
        width: 100%;
        height: 100%;
        object-fit: contain;
    }

    .event-main {
        min-width: 0;
    }

    .event-heading {
        display: flex;
        align-items: center;
        flex-wrap: wrap;
        gap: var(--sl-spacing-x-small);
        min-height: var(--sl-input-height-small);
    }

    .event-title {
        color: var(--sl-color-neutral-900);
        font-size: var(--sl-font-size-large);
        font-weight: var(--sl-font-weight-semibold);
        text-decoration: none;
    }

    .event-row:hover .event-title {
        color: var(--sl-color-primary-700);
        text-decoration: underline;
    }

    .event-date,
    .ticket-summary,
    .sales-meta {
        display: flex;
        align-items: center;
        gap: var(--sl-spacing-2x-small);
    }

    .event-date {
        margin-top: var(--sl-spacing-2x-small);
        color: var(--sl-color-gray-600);
        font-size: var(--sl-font-size-small);
    }

    .sales-row {
        display: grid;
        grid-template-columns: minmax(180px, 1fr) minmax(200px, 1.5fr);
        align-items: end;
        gap: var(--sl-spacing-large);
        margin-top: var(--sl-spacing-small);
        max-width: 720px;
    }

    .sales-meta {
        justify-content: space-between;
        color: var(--sl-color-gray-600);
        font-size: var(--sl-font-size-x-small);
        margin-bottom: var(--sl-spacing-2x-small);
    }

    .sales-progress {
        width: 100%;
    }

    sl-progress-bar {
        --height: var(--sl-spacing-2x-small);
        --indicator-color: var(--sl-color-primary-600);
        --track-color: var(--sl-color-gray-100);
    }

    sl-progress-bar.nearly-full {
        --indicator-color: var(--sl-color-warning-600);
    }

    .payment-warning {
        color: var(--sl-color-warning-700);
        font-size: var(--sl-font-size-small);
    }

    alfio-pending-payments-count {
        align-self: center;
    }

    .card-footer sl-button::part(base) {
        padding-inline: 0;
    }

    .state-message {
        padding: var(--sl-spacing-large);
    }

    @media (max-width: 640px) {
        .event-row {
            padding: var(--sl-spacing-medium);
        }

        .sales-row {
            grid-template-columns: 1fr;
            gap: var(--sl-spacing-small);
        }
    }
`;

/* the dashed drop target of a file picker (components/file-upload.ts, components/image-upload.ts) */
export const dropZone = css`
    .drop-zone {
        border: 2px dashed var(--sl-input-border-color);
        border-radius: var(--sl-input-border-radius);
        padding: var(--sl-spacing-3x-large) var(--sl-spacing-large);
        text-align: center;
        cursor: pointer;
        transition: border-color 0.15s ease, background-color 0.15s ease;
        background-color: var(--sl-color-neutral-5);
        outline: none;
    }

    .drop-zone:focus-visible {
        border-color: var(--sl-color-primary-500);
        background-color: var(--sl-color-primary-100);
        box-shadow: 0 0 0 3px var(--sl-color-primary-200);
    }

    .drop-zone:hover {
        border-color: var(--sl-color-primary-300);
        background-color: var(--sl-color-primary-50);
    }

    .drop-zone.drag-over {
        border-color: var(--sl-color-primary-500);
        background-color: var(--sl-color-primary-100);
    }

    .drop-zone-icon {
        color: var(--sl-color-primary-400);
        margin-bottom: var(--sl-spacing-small);
    }

    .drop-zone-icon sl-icon {
        font-size: var(--sl-font-size-4x-large);
    }

    .drop-zone-prompt {
        margin: var(--sl-spacing-small) 0 0;
        color: var(--sl-color-gray-600);
        font-size: var(--sl-font-size-small);
    }
`;
