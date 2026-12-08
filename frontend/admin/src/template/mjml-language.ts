import {html} from '@codemirror/lang-html';
import {LanguageSupport} from '@codemirror/language';
import {Decoration, DecorationSet, EditorView, MatchDecorator, ViewPlugin, ViewUpdate} from '@codemirror/view';

/**
 * MJML support for the template editor. CodeMirror has no MJML mode: MJML is XML-like, so the HTML support
 * highlights its tags and attributes (self-closing tags such as <mj-image /> included), and the Mustache tags
 * ("{{ticketUrl}}", "{{#i18n}}…{{/i18n}}") are highlighted on top, wherever they are, attributes included.
 */
const mustacheTags = new MatchDecorator({
    regexp: /\{\{\{?[^{}]*}?}}/g,
    decoration: Decoration.mark({class: 'cm-mustache-tag'}),
});

const mustacheHighlight = ViewPlugin.fromClass(class {
    decorations: DecorationSet;

    constructor(view: EditorView) {
        this.decorations = mustacheTags.createDeco(view);
    }

    update(update: ViewUpdate): void {
        this.decorations = mustacheTags.updateDeco(update, this.decorations);
    }
}, {
    decorations: (plugin) => plugin.decorations,
});

const mustacheTheme = EditorView.baseTheme({
    // the HTML highlighting colors the tokens inside the tag (e.g. an attribute value): the tag color wins
    '.cm-mustache-tag, .cm-mustache-tag *': {
        color: 'var(--sl-color-warning-700)',
        fontWeight: 'var(--sl-font-weight-semibold)',
    },
});

export function mjmlLanguage(): LanguageSupport {
    const htmlSupport = html({selfClosingTags: true});
    return new LanguageSupport(htmlSupport.language, [htmlSupport.support, mustacheHighlight, mustacheTheme]);
}
