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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HtmlTemplateValidatorTest {

    @Test
    void anEmailWithLinksImagesStylesAndMustacheIsAccepted() {
        var html = """
            <!doctype html>
            <html><head>
              <meta http-equiv="Content-Type" content="text/html; charset=UTF-8">
              <link href="https://fonts.googleapis.com/css?family=Source+Sans+Pro" rel="stylesheet" type="text/css">
              <style>@import url(https://fonts.googleapis.com/css?family=Source+Sans+Pro); .wallet img { width: 100% }</style>
            </head><body style="background: url('{{baseUrl}}/bg.png')">
              <!--[if mso | IE]><table role="presentation"><tr><td><![endif]-->
              <a href="{{baseUrl}}/event/{{event.shortName}}"><img src="{{baseUrl}}/file/{{event.fileBlobId}}" alt="{{event.displayName}}"></a>
              <a href="mailto:{{organization.email}}">{{organization.email}}</a> <a href="tel:+41441234567">call</a>
              <a href="#top">top</a> <img src="cid:logo"> <img src="data:image/png;base64,iVBORw0KGgo=">
              {{#i18n}}email.kind-regards{{/i18n}} {{^hasRefund}}no refund{{/hasRefund}}
              <!--[if mso | IE]></td></tr></table><![endif]-->
            </body></html>""";
        assertEquals(List.of(), HtmlTemplateValidator.validate(html));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<script>alert(1)</script>",
        "<p><iframe src=\"https://evil.example\"></iframe></p>",
        "<object data=\"x.swf\"></object>",
        "<embed src=\"x.swf\">",
        "<form action=\"https://evil.example\"><input name=\"password\"></form>",
        "<base href=\"https://evil.example/\">",
        "<svg><a xlink:href=\"https://alf.io\">x</a></svg>",
        "<math><mi>x</mi></math>",
        "<link rel=\"import\" href=\"https://evil.example/x.html\">",
        "<meta http-equiv=\"refresh\" content=\"0;url=https://evil.example\">",
    })
    void activeElementsAreRejected(String html) {
        assertRejected(html);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<img src=\"x.png\" onerror=\"alert(1)\">",
        "<a href=\"https://alf.io\" ONCLICK=\"alert(1)\">x</a>",
        "<body onload=\"alert(1)\">x</body>",
        "<p on{{x}}mouseover=\"alert(1)\">x</p>",
    })
    void eventHandlersAreRejected(String html) {
        assertRejected(html);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<a href=\"javascript:alert(1)\">x</a>",
        "<a href=\"JavaScript:alert(1)\">x</a>",
        "<a href=\" javascript:alert(1)\">x</a>",
        "<a href=\"java&#09;script:alert(1)\">x</a>",
        "<a href=\"&#106;avascript:alert(1)\">x</a>",
        "<a href=\"java{{!hidden}}script:alert(1)\">x</a>",
        "<a href=\"vbscript:msgbox(1)\">x</a>",
        "<a href=\"data:text/html;base64,PHNjcmlwdD4=\">x</a>",
        "<img src=\"data:image/svg+xml;base64,PHN2Zz4=\">",
        "<img srcset=\"ok.png 1x, javascript:alert(1) 2x\">",
        "<table background=\"javascript:alert(1)\"><tr><td>x</td></tr></table>",
    })
    void dangerousUrlsAreRejected(String html) {
        assertRejected(html);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<p style=\"width: expression(alert(1))\">x</p>",
        "<p style=\"background: url(javascript:alert(1))\">x</p>",
        "<p style=\"background: url('data:text/html,x')\">x</p>",
        "<p style=\"-moz-binding: url(https://evil.example/x.xml#x)\">x</p>",
        "<style>p { behavior: url(x.htc) }</style>",
        "<style>p { width: expr/* */ession(alert(1)) }</style>",
    })
    void scriptsInStylesAreRejected(String html) {
        assertRejected(html);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<p>{{{ticket.fullName}}}</p>",
        "<p>{{& ticket.fullName}}</p>",
        "<p>{{=<% %>=}}<%ticket.fullName%></p>",
        "<p>{{> partial}}</p>",
    })
    void unescapedMustacheIsRejected(String html) {
        assertRejected(html);
    }

    @Test
    void theContentOfConditionalCommentsIsChecked() {
        assertRejected("<!--[if mso]><script>alert(1)</script><![endif]-->");
        assertRejected("<!--[if mso | IE]><a href=\"javascript:alert(1)\">x</a><![endif]-->");
        // an ordinary comment is not read by any client
        assertTrue(HtmlTemplateValidator.validate("<!-- <script>alert(1)</script> -->").isEmpty());
    }

    @Test
    void theProblemsAreDescribedOnce() {
        var problems = HtmlTemplateValidator.validate("<script>a</script><script>b</script><a href=\"javascript:x\">x</a>");
        assertEquals(2, problems.size(), problems.toString());
        assertTrue(problems.get(0).contains("<script>"));
        assertTrue(problems.get(1).contains("javascript:"));
    }

    private static void assertRejected(String html) {
        assertFalse(HtmlTemplateValidator.validate(html).isEmpty(), html);
    }
}
