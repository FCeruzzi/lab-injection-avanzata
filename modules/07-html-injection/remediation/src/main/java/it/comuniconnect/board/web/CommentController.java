package it.comuniconnect.board.web;

import it.comuniconnect.board.security.AuthInterceptor;
import it.comuniconnect.board.security.SessionUser;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.HtmlUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class CommentController {

    private static final int MAX_LENGTH = 2000;

    private final List<Comment> comments = new ArrayList<>();

    // Pubblica un commento sulla bacheca.
    @PostMapping("/comments")
    public synchronized Map<String, Object> publish(
            @RequestBody CommentRequest body,
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {

        if (body == null || body.author() == null || body.text() == null) {
            throw new InvalidRequestException("author e text richiesti");
        }
        if (body.author().length() > 200 || body.text().length() > MAX_LENGTH) {
            throw new InvalidRequestException("Commento troppo lungo");
        }
        comments.add(new Comment(body.author(), body.text()));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("count", comments.size());
        return result;
    }

    // Rende la bacheca come frammento HTML.
    // CORRETTO: autore e testo sono trattati come DATI, non come markup. Ogni
    // valore fornito dall'utente viene codificato in entita' HTML
    // (HtmlUtils.htmlEscape) prima di entrare nel documento: i caratteri
    // < > & " ' diventano entita' e il markup iniettato e' reso come testo
    // letterale, non interpretato dal browser.
    @GetMapping("/board")
    public synchronized Map<String, Object> board(
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {

        StringBuilder html = new StringBuilder("<ul class=\"board\">");
        for (Comment c : comments) {
            html.append("<li><b>")
                .append(HtmlUtils.htmlEscape(c.author()))
                .append("</b>: ")
                .append(HtmlUtils.htmlEscape(c.text()))
                .append("</li>");
        }
        html.append("</ul>");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("html", html.toString());
        return result;
    }

    private record Comment(String author, String text) {}

    public record CommentRequest(String author, String text) {}
}
