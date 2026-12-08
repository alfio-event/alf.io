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

import ch.digitalfondue.jfiveparse.Element;
import ch.digitalfondue.jfiveparse.JFiveParse;
import ch.digitalfondue.jfiveparse.Node;
import ch.digitalfondue.jfiveparse.Text;
import org.apache.commons.lang3.StringUtils;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Generates the text/plain version of an HTML e-mail, e.g. one rendered from an MJML template.
 * <ul>
 *     <li>block elements (paragraphs, headings, table rows, …) start a new line; paragraphs, headings and lists
 *     are separated by an empty line</li>
 *     <li>the cells of a table row are joined on the same line</li>
 *     <li>a link becomes "text (url)", or just the URL when its text contains the URL or it has no text.
 *     The links to an e-mail address or a phone number show the address or the number instead of the URL.
 *     The links that the caller excludes are left out, with their content</li>
 *     <li>an image becomes its alternative text</li>
 *     <li>the head, styles, scripts, comments and the hidden elements (e.g. the preview text of MJML) are skipped</li>
 *     <li>the whitespace is collapsed, except in &lt;pre&gt; and in elements styled with "white-space: pre"</li>
 * </ul>
 */
public final class HtmlToText {

    private static final Set<String> SKIPPED = Set.of("head", "style", "script", "title", "template", "noscript");
    private static final Set<String> PARAGRAPHS = Set.of("p", "h1", "h2", "h3", "h4", "h5", "h6", "ul", "ol", "blockquote", "table");
    private static final Set<String> LINES = Set.of("div", "section", "article", "header", "footer", "tr", "li", "center",
        "dt", "dd", "dl", "address", "figure", "figcaption", "tbody", "thead", "tfoot", "form");
    private static final Set<String> CELLS = Set.of("td", "th");
    private static final Pattern WHITESPACE = Pattern.compile("[ \\t\\n\\r\\f\\u00A0]+");
    private static final Pattern HIDDEN = Pattern.compile("display\\s*:\\s*none|visibility\\s*:\\s*hidden|mso-hide\\s*:\\s*all");
    private static final Pattern PREFORMATTED = Pattern.compile("white-space\\s*:\\s*pre");
    // a line break produced by a block element
    private static final char LINE_BREAK = '\n';
    // a line break inside preformatted text, which must survive the clean up
    private static final char PRESERVED_LINE_BREAK = '\u2028';
    // the boundaries of a preformatted text, whose spaces must survive the clean up (private use characters)
    private static final char PRESERVED_START = '\uE000';
    private static final char PRESERVED_END = '\uE001';
    private static final Pattern SPACES = Pattern.compile(" {2,}");

    private final Predicate<String> excludedLink;
    private final StringBuilder out = new StringBuilder();
    private int preformattedDepth = 0;
    // the line breaks to write before the next text: 1 for a new line, 2 for an empty line.
    // Two consecutive blocks don't add up: the larger break wins
    private int pendingBreaks = 0;

    private HtmlToText(Predicate<String> excludedLink) {
        this.excludedLink = excludedLink;
    }

    /**
     * @param html the HTML document or fragment
     * @return the text version, with at most one empty line between blocks
     */
    public static String convert(String html) {
        return convert(html, _ -> false);
    }

    /**
     * @param html the HTML document or fragment
     * @param excludedLink the links to leave out of the text version, with their content, by href
     * @return the text version, with at most one empty line between blocks
     */
    public static String convert(String html, Predicate<String> excludedLink) {
        if (StringUtils.isBlank(html)) {
            return "";
        }
        var converter = new HtmlToText(excludedLink);
        converter.visit(JFiveParse.parse(html));
        return cleanUp(converter.out.toString());
    }

    private void visit(Node node) {
        if (node instanceof Text text) {
            appendText(text.getData());
        } else if (node instanceof Element element) {
            visitElement(element);
        } else if (node.getNodeType() == Node.DOCUMENT_NODE) {
            visitChildren(node);
        }
        // comments (e.g. the conditional comments for Outlook) and the document type are skipped
    }

    private void visitElement(Element element) {
        var name = element.getNodeName().toLowerCase(Locale.ROOT);
        if (SKIPPED.contains(name) || isHidden(element)) {
            return;
        }
        boolean preformatted = "pre".equals(name) || PREFORMATTED.matcher(styleOf(element)).find();
        if (preformatted) {
            preformattedDepth++;
        }
        switch (name) {
            case "br" -> {
                // unlike a block, every <br> counts: two of them leave an empty line
                writePendingBreaks();
                out.append(LINE_BREAK);
            }
            case "hr" -> {
                paragraphBreak();
                appendText("----------");
                paragraphBreak();
            }
            case "img" -> appendText(StringUtils.trimToEmpty(element.getAttribute("alt")));
            case "a" -> visitLink(element);
            case "li" -> {
                lineBreak();
                appendText("- ");
                visitChildren(element);
                lineBreak();
            }
            default -> visitBlockOrInline(name, element);
        }
        if (preformatted) {
            preformattedDepth--;
        }
    }

    private void visitBlockOrInline(String name, Element element) {
        if (PARAGRAPHS.contains(name) || "pre".equals(name)) {
            paragraphBreak();
            visitChildren(element);
            paragraphBreak();
        } else if (LINES.contains(name)) {
            lineBreak();
            visitChildren(element);
            lineBreak();
        } else if (CELLS.contains(name)) {
            out.append(' ');
            visitChildren(element);
            out.append(' ');
        } else {
            visitChildren(element);
        }
    }

    private void visitLink(Element element) {
        var href = StringUtils.trimToEmpty(element.getAttribute("href"));
        if (excludedLink.test(href)) {
            return;
        }
        writePendingBreaks();
        int start = out.length();
        visitChildren(element);
        var text = normalize(out.substring(start));
        var destination = destinationOf(href);
        if (destination.isEmpty() || text.contains(destination)) {
            return;
        }
        if (text.isEmpty()) {
            out.setLength(start);
            out.append(destination);
        } else {
            out.append(" (").append(destination).append(')');
        }
    }

    /**
     * What the reader of the text version needs to follow a link: the URL, or the address of a "mailto:"
     * link and the number of a "tel:" link, without their scheme. Empty for the anchors in the same page.
     */
    private static String destinationOf(String href) {
        if (href.isEmpty() || href.startsWith("#")) {
            return "";
        }
        var lowerCase = href.toLowerCase(Locale.ROOT);
        if (lowerCase.startsWith("mailto:")) {
            // the query holds the subject and body of the message, which the reader doesn't need
            var address = StringUtils.substringBefore(href.substring("mailto:".length()), "?");
            return URLDecoder.decode(address.replace("+", "%2B"), StandardCharsets.UTF_8);
        }
        if (lowerCase.startsWith("tel:")) {
            return href.substring("tel:".length());
        }
        return href;
    }

    private void visitChildren(Node node) {
        for (var child : node.getChildNodes()) {
            visit(child);
        }
    }

    private void appendText(String text) {
        if (preformattedDepth > 0) {
            writePendingBreaks();
            // keep the spaces and line breaks of the text: mark them so that the clean up leaves them alone
            out.append(PRESERVED_START)
                .append(text.replace("\r\n", "\n").replace('\n', PRESERVED_LINE_BREAK))
                .append(PRESERVED_END);
        } else if (StringUtils.isWhitespace(text)) {
            // the whitespace between two blocks must not anticipate the break that separates them
            if (pendingBreaks == 0) {
                out.append(' ');
            }
        } else {
            writePendingBreaks();
            out.append(WHITESPACE.matcher(text).replaceAll(" "));
        }
    }

    private void writePendingBreaks() {
        if (!out.isEmpty()) {
            out.repeat(String.valueOf(LINE_BREAK), pendingBreaks);
        }
        pendingBreaks = 0;
    }

    private void lineBreak() {
        pendingBreaks = Math.max(pendingBreaks, 1);
    }

    private void paragraphBreak() {
        pendingBreaks = 2;
    }

    private static boolean isHidden(Element element) {
        return element.hasAttribute("hidden") || HIDDEN.matcher(styleOf(element)).find();
    }

    private static String styleOf(Element element) {
        return Objects.toString(element.getAttribute("style"), "").toLowerCase(Locale.ROOT);
    }

    private static String normalize(String text) {
        return WHITESPACE.matcher(text).replaceAll(" ").strip();
    }

    /**
     * Trims every line, collapses the spaces inside it, and keeps at most one empty line between two blocks.
     */
    private static String cleanUp(String text) {
        List<String> lines = new ArrayList<>();
        boolean previousEmpty = true;
        for (var rawLine : text.split(String.valueOf(LINE_BREAK), -1)) {
            var line = collapseSpaces(rawLine);
            if (line.isEmpty()) {
                if (!previousEmpty) {
                    lines.add("");
                }
                previousEmpty = true;
            } else {
                lines.add(line);
                previousEmpty = false;
            }
        }
        while (!lines.isEmpty() && lines.getLast().isEmpty()) {
            lines.removeLast();
        }
        return String.join("\n", lines);
    }

    /**
     * Collapses the spaces of a line and trims it, except inside the preformatted texts
     */
    private static String collapseSpaces(String line) {
        var result = new StringBuilder();
        int position = 0;
        while (position < line.length()) {
            int start = line.indexOf(PRESERVED_START, position);
            if (start < 0) {
                result.append(SPACES.matcher(line.substring(position)).replaceAll(" "));
                break;
            }
            result.append(SPACES.matcher(line.substring(position, start)).replaceAll(" "));
            int end = line.indexOf(PRESERVED_END, start);
            if (end < 0) {
                end = line.length();
            }
            // the markers stay until the line is trimmed, so that the leading spaces of the preformatted text survive
            result.append(line, start, Math.min(end + 1, line.length()));
            position = end + 1;
        }
        var trimmed = result.toString().strip()
            .replace(String.valueOf(PRESERVED_START), "")
            .replace(String.valueOf(PRESERVED_END), "")
            .replace(PRESERVED_LINE_BREAK, '\n');
        if (trimmed.isBlank()) {
            return "";
        }
        return trimmed;
    }
}
