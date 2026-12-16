package it.comuniconnect.board.web;

import it.comuniconnect.board.security.AuthInterceptor;
import it.comuniconnect.board.security.SessionUser;
import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.HtmlUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class CommentController {

    private static final PolicyFactory COMMENT_POLICY = new HtmlPolicyBuilder()
            .allowElements("a", "strong", "em")
            .allowAttributes("href").onElements("a")
            .allowUrlProtocols("http", "https")
            .toFactory();

    private final List<Comment> comments = new ArrayList<>();

    // Pubblica un commento sulla bacheca.
    @PostMapping("/comments")
    public synchronized Map<String, Object> publish(
            @RequestBody CommentRequest body,
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {

        if (body == null || body.author() == null || body.text() == null) {
            throw new InvalidRequestException("author e text richiesti");
        }
        comments.add(new Comment(body.author(), body.text()));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("count", comments.size());
        return result;
    }

    // Il filtro blocca gli script, ma consente di iniettare link nella bacheca.
    @GetMapping("/board")
    public synchronized Map<String, Object> board(
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {

        StringBuilder html = new StringBuilder("<ul class=\"board\">");
        for (Comment c : comments) {
            html.append("<li><b>").append(HtmlUtils.htmlEscape(c.author())).append("</b>: ")
                    .append(COMMENT_POLICY.sanitize(c.text())).append("</li>");
        }
        html.append("</ul>");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("html", html.toString());
        return result;
    }

    private record Comment(String author, String text) {}

    public record CommentRequest(String author, String text) {}
}
