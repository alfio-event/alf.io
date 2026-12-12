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

import ch.digitalfondue.mjml4j.Mjml4j;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HtmlToTextTest {

    @Test
    void emptyInput() {
        assertEquals("", HtmlToText.convert(null));
        assertEquals("", HtmlToText.convert("   "));
    }

    @Test
    void paragraphsAreSeparatedByAnEmptyLine() {
        var html = "<html><body><h1>Thank you</h1><p>Your   reservation\n is confirmed.</p><p>See you soon</p></body></html>";
        assertEquals("Thank you\n\nYour reservation is confirmed.\n\nSee you soon", HtmlToText.convert(html));
    }

    @Test
    void lineBreaksAndBlocks() {
        var html = "<div>first line<br>second line</div><div>third line</div>";
        assertEquals("first line\nsecond line\nthird line", HtmlToText.convert(html));
    }

    @Test
    void links() {
        var html = "<p><a href=\"https://alf.io/ticket\">View your ticket</a></p>"
            + "<p><a href=\"https://alf.io/same\">https://alf.io/same</a></p>"
            + "<p><a href=\"https://alf.io/image\"><img src=\"x.png\"></a></p>"
            + "<p><a href=\"mailto:info@alf.io\">info@alf.io</a></p>";
        assertEquals("View your ticket (https://alf.io/ticket)\n\nhttps://alf.io/same\n\nhttps://alf.io/image\n\ninfo@alf.io", HtmlToText.convert(html));
    }

    @Test
    void emailAndPhoneLinksShowTheirDestination() {
        var html = "<p><a href=\"mailto:support@example.org?subject=Help\">Contact support</a></p>"
            + "<p><a href=\"mailto:support@example.org\">Write to support@example.org</a></p>"
            + "<p><a href=\"tel:+41441234567\">Call us</a></p>"
            + "<p><a href=\"tel:+41441234567\">+41441234567</a></p>"
            + "<p><a href=\"#top\">Top</a></p>"
            + "<p><a href=\"mailto:sales%ops@example.org\">Sales</a></p>";
        assertEquals("Contact support (support@example.org)\n\nWrite to support@example.org\n\nCall us (+41441234567)\n\n+41441234567\n\nTop\n\nSales (sales%ops@example.org)",
            HtmlToText.convert(html));
    }

    @Test
    void linksWhoseTextContainsTheUrlAreNotRepeated() {
        var html = "<p><a href=\"https://alf.io\">Visit https://alf.io today</a></p>";
        assertEquals("Visit https://alf.io today", HtmlToText.convert(html));
    }

    @Test
    void excludedLinksAreLeftOutWithTheirContent() {
        var html = "<p>Ticket</p><p><a href=\"https://alf.io/wallet/1\"><img src=\"badge.png\" alt=\"Add to wallet\"></a></p><p>Bye</p>";
        assertEquals("Ticket\n\nBye", HtmlToText.convert(html, href -> href.contains("/wallet/")));
    }

    @Test
    void imagesBecomeTheirAlternativeText() {
        assertEquals("Add to Google Wallet", HtmlToText.convert("<p><img src=\"badge.png\" alt=\"Add to Google Wallet\"></p>"));
    }

    @Test
    void tableRowsAreLinesAndCellsAreJoined() {
        var html = "<table><tr><td>Category</td><td>Standard</td></tr><tr><th>Price</th><td>CHF 10.00</td></tr></table>";
        assertEquals("Category Standard\nPrice CHF 10.00", HtmlToText.convert(html));
    }

    @Test
    void lists() {
        var html = "<p>Bring:</p><ul><li>your ticket</li><li>an ID</li></ul><p>Thanks</p>";
        assertEquals("Bring:\n\n- your ticket\n- an ID\n\nThanks", HtmlToText.convert(html));
    }

    @Test
    void entitiesAreDecoded() {
        assertEquals("Fish & Chips < 10 € — \"great\"", HtmlToText.convert("<p>Fish &amp; Chips &lt; 10 &euro; &mdash; &quot;great&quot;</p>"));
    }

    @Test
    void headStylesScriptsCommentsAndHiddenElementsAreSkipped() {
        var html = "<html><head><title>Title</title><style>p { color: red; }</style></head><body>"
            + "<div style=\"display:none;font-size:1px\">preview text</div>"
            + "<!--[if mso]><table><tr><td>outlook only</td></tr></table><![endif]-->"
            + "<script>alert('x')</script>"
            + "<p>visible</p></body></html>";
        assertEquals("visible", HtmlToText.convert(html));
    }

    @Test
    void preformattedTextKeepsItsLineBreaks() {
        var html = "<div style=\"white-space: pre;\">Organizer\nStreet 1\n8000 Zurich</div><pre>a\nb</pre>";
        assertEquals("Organizer\nStreet 1\n8000 Zurich\n\na\nb", HtmlToText.convert(html));
    }

    @Test
    void preformattedTextKeepsItsSpaces() {
        var html = "<p>Seats:</p><pre>  A    B\n    C  </pre><p>Normal    text</p>";
        assertEquals("Seats:\n\n  A    B\n    C  \n\nNormal text", HtmlToText.convert(html));
    }

    @Test
    void horizontalRule() {
        assertEquals("above\n\n----------\n\nbelow", HtmlToText.convert("<p>above</p><hr><p>below</p>"));
    }

    @Test
    void renderedMjml() {
        var mjml = """
            <mjml>
              <mj-head><mj-preview>hidden preview</mj-preview></mj-head>
              <mj-body>
                <mj-section>
                  <mj-column>
                    <mj-text>Hello Jane</mj-text>
                    <mj-button href="https://alf.io/ticket">View ticket</mj-button>
                  </mj-column>
                </mj-section>
                <mj-section>
                  <mj-column><mj-text>Left</mj-text></mj-column>
                  <mj-column><mj-text>Right</mj-text></mj-column>
                </mj-section>
              </mj-body>
            </mjml>
            """;
        var text = HtmlToText.convert(Mjml4j.render(mjml));
        assertFalse(text.contains("hidden preview"), text);
        assertFalse(text.contains("{"), "no CSS in the text: " + text);
        assertTrue(text.contains("Hello Jane"), text);
        assertTrue(text.contains("View ticket (https://alf.io/ticket)"), text);
        assertTrue(text.indexOf("Left") < text.indexOf("Right"), text);
        assertFalse(text.contains("\n\n\n"), "at most one empty line: " + text);
    }
}
