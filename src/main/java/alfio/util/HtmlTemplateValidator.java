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

import ch.digitalfondue.jfiveparse.Comment;
import ch.digitalfondue.jfiveparse.Element;
import ch.digitalfondue.jfiveparse.JFiveParse;
import ch.digitalfondue.jfiveparse.Node;
import ch.digitalfondue.jfiveparse.Text;
import org.apache.commons.lang3.StringUtils;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks the HTML compiled from a customized MJML template for content that has no place in an e-mail
 * and could be used to attack its recipients, or the organizers who preview it:
 * <ul>
 *     <li>scripts, frames, plugins, forms and the other active elements</li>
 *     <li>event handler attributes (onclick, onerror, …)</li>
 *     <li>links and resources with a scheme other than http, https, mailto, tel and cid (e.g. javascript:),
 *     except data: images</li>
 *     <li>scripts in styles (expression(), javascript: URLs, …)</li>
 *     <li>Mustache tags that output a value without escaping it ({{{value}}}, {{&amp;value}}),
 *     change the delimiters or include partials</li>
 * </ul>
 * The Mustache tags are removed before the HTML is checked, so that they cannot hide forbidden content,
 * e.g. {@code java{{!}}script:}. The content of the conditional comments for Outlook is checked as well.
 */
public final class HtmlTemplateValidator {

    private static final Set<String> FORBIDDEN_ELEMENTS = Set.of("script", "iframe", "frame", "frameset", "object",
        "embed", "applet", "form", "input", "button", "textarea", "select", "base", "svg", "math", "portal");
    private static final Set<String> URL_ATTRIBUTES = Set.of("href", "src", "action", "formaction", "background",
        "poster", "cite", "longdesc", "lowsrc", "dynsrc", "data", "xlink:href", "srcset", "codebase");
    private static final Set<String> ALLOWED_SCHEMES = Set.of("http", "https", "mailto", "tel", "cid");
    private static final Pattern DATA_IMAGE = Pattern.compile("^data:image/(?:png|gif|jpe?g|webp)[;,]");
    private static final Pattern MUSTACHE_UNESCAPED = Pattern.compile("\\{\\{\\{|\\{\\{\\s*[&=>]");
    private static final Pattern MUSTACHE_TAG = Pattern.compile("\\{\\{[^{}]*}}");
    private static final Pattern SCHEME = Pattern.compile("^([a-z][a-z0-9+.\\-]*):");
    private static final Pattern CONTROL_AND_SPACE = Pattern.compile("[\\x00-\\x20\\x7F]+");
    private static final Pattern CSS_COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern CSS_SCRIPT = Pattern.compile("expression\\s*\\(|javascript\\s*:|vbscript\\s*:|-moz-binding|behavior\\s*:");
    private static final Pattern CSS_URL = Pattern.compile("url\\s*\\(\\s*['\"]?([^'\")]*)");
    private static final Pattern CONDITIONAL_COMMENT = Pattern.compile("^\\[if[^]]*]>(.*)<!\\[endif]$", Pattern.DOTALL);
    private static final String STYLE = "style";

    private final Set<String> problems = new LinkedHashSet<>();

    private HtmlTemplateValidator() {
    }

    /**
     * @param html the HTML Mustache template, as compiled from MJML
     * @return the problems found, described for the user; empty if the template is safe
     */
    public static List<String> validate(String html) {
        var validator = new HtmlTemplateValidator();
        if (StringUtils.isBlank(html)) {
            return List.of();
        }
        if (MUSTACHE_UNESCAPED.matcher(html).find()) {
            validator.problems.add("Mustache tags that are not escaped ({{{value}}}, {{&value}}), change the delimiters or include partials are not allowed");
        }
        var withoutMustache = MUSTACHE_TAG.matcher(html).replaceAll("");
        validator.visit(JFiveParse.parse(withoutMustache));
        return List.copyOf(validator.problems);
    }

    private void visit(Node node) {
        switch (node) {
            case Element element -> visitElement(element);
            case Comment comment -> visitComment(comment);
            case Text _ -> {
                // text cannot run anything
            }
            default -> visitChildren(node.getChildNodes());
        }
    }

    private void visitChildren(List<Node> nodes) {
        for (var child : nodes) {
            visit(child);
        }
    }

    private void visitElement(Element element) {
        var name = element.getNodeName().toLowerCase(Locale.ROOT);
        if (FORBIDDEN_ELEMENTS.contains(name)) {
            problems.add("<" + name + "> elements are not allowed");
            return;
        }
        checkSpecialElement(name, element);
        for (var attribute : element.getAttributes()) {
            checkAttribute(name, attribute.getName().toLowerCase(Locale.ROOT), Objects.toString(attribute.getValue(), ""));
        }
        if (STYLE.equals(name)) {
            checkStyle(name, textOf(element));
        }
        visitChildren(element.getChildNodes());
    }

    /**
     * &lt;link&gt; is allowed only for the style sheets of the web fonts, &lt;meta&gt; must not redirect
     */
    private void checkSpecialElement(String name, Element element) {
        if ("link".equals(name) && !"stylesheet".equalsIgnoreCase(StringUtils.trimToEmpty(element.getAttribute("rel")))) {
            problems.add("<link> elements are allowed only for style sheets");
        } else if ("meta".equals(name) && "refresh".equalsIgnoreCase(StringUtils.trimToEmpty(element.getAttribute("http-equiv")))) {
            problems.add("<meta http-equiv=\"refresh\"> is not allowed");
        }
    }

    private void checkAttribute(String elementName, String attributeName, String value) {
        if (attributeName.startsWith("on")) {
            problems.add("event handler attributes are not allowed: " + attributeName + " on <" + elementName + ">");
        } else if (STYLE.equals(attributeName)) {
            checkStyle(elementName, value);
        } else if ("srcset".equals(attributeName)) {
            for (var candidate : value.split(",")) {
                checkUrl(elementName, attributeName, StringUtils.substringBefore(candidate.strip(), " "));
            }
        } else if (URL_ATTRIBUTES.contains(attributeName)) {
            checkUrl(elementName, attributeName, value);
        }
    }

    private void checkUrl(String elementName, String attributeName, String url) {
        // browsers ignore the spaces and control characters in a scheme, e.g. "java\tscript:"
        var normalized = CONTROL_AND_SPACE.matcher(url).replaceAll("").toLowerCase(Locale.ROOT);
        Matcher scheme = SCHEME.matcher(normalized);
        if (!scheme.find() || ALLOWED_SCHEMES.contains(scheme.group(1)) || DATA_IMAGE.matcher(normalized).find()) {
            return;
        }
        problems.add("links with the \"" + scheme.group(1) + ":\" scheme are not allowed: " + attributeName + " on <" + elementName + ">");
    }

    private void checkStyle(String elementName, String css) {
        var withoutComments = CSS_COMMENT.matcher(css).replaceAll("").toLowerCase(Locale.ROOT);
        if (CSS_SCRIPT.matcher(withoutComments).find()) {
            problems.add("scripts in styles are not allowed: <" + elementName + ">");
        }
        Matcher url = CSS_URL.matcher(withoutComments);
        while (url.find()) {
            checkUrl(elementName, STYLE, url.group(1));
        }
    }

    /**
     * The conditional comments are read by Outlook as HTML: their content is checked as such
     */
    private void visitComment(Comment comment) {
        Matcher conditional = CONDITIONAL_COMMENT.matcher(Objects.toString(comment.getData(), ""));
        if (conditional.find()) {
            visitChildren(JFiveParse.parseFragment(conditional.group(1)));
        }
    }

    private static String textOf(Element element) {
        var text = new StringBuilder();
        for (var child : element.getChildNodes()) {
            if (child instanceof Text t) {
                text.append(t.getData());
            }
        }
        return text.toString();
    }
}
