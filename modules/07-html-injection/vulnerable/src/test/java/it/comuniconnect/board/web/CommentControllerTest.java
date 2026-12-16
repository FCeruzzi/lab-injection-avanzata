package it.comuniconnect.board.web;

import it.comuniconnect.board.security.SessionUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CommentControllerTest {

    private final SessionUser user = new SessionUser(1, "operator", "Operator", "OPERATOR", null);
    private CommentController controller;

    @BeforeEach
    void setUp() {
        controller = new CommentController();
    }

    @Test
    void allowsLinksAndFormattingInPublishedText() {
        String html = publishAndRender("Comune",
                "Avviso: <strong>informazioni</strong> su <a href=\"https://example.com/\">questo sito</a>");

        assertThat(html).contains("<strong>informazioni</strong>")
                .contains("<a href=\"https://example.com/\">questo sito</a>");
    }

    @Test
    void removesScriptVectorsFromPublishedText() {
        String html = publishAndRender("Comune",
                "<script>alert(1)</script><img src=x onerror=alert(1)>"
                        + "<a href=\"jav&#x61;script:alert(1)\" onclick=\"alert(1)\">link</a>"
                        + "<a href=\"https://example.com/\" onclick=\"alert(1)\">sito</a>"
                        + "<svg onload=alert(1)></svg>");

        assertThat(html).doesNotContain("<script", "<img", "<svg", "onerror", "onclick", "onload",
                "javascript:", "jav&#x61;script:")
                .contains("<a href=\"https://example.com/\">sito</a>");
    }

    @Test
    void escapesAuthorInsteadOfTreatingItAsHtml() {
        String html = publishAndRender("</b><img src=x onerror=alert(1)>", "Testo");

        assertThat(html).contains("&lt;/b&gt;&lt;img src=x onerror=alert(1)&gt;")
                .doesNotContain("<img");
    }

    private String publishAndRender(String author, String text) {
        controller.publish(new CommentController.CommentRequest(author, text), user);
        return (String) controller.board(user).get("html");
    }
}
