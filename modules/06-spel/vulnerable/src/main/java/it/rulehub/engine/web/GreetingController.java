package it.rulehub.engine.web;

import it.rulehub.engine.security.AuthInterceptor;
import it.rulehub.engine.security.SessionUser;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class GreetingController {

    private final ExpressionParser parser = new SpelExpressionParser();

    @PostMapping("/greetings")
    public Map<String, String> greet(
            @RequestBody GreetingRequest body,
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {

        if (body == null || body.name() == null || body.name().isBlank()) {
            throw new InvalidRequestException("Nome richiesto");
        }

        // VULNERABILE: il nome diventa parte del codice SpEL, anziche' un dato.
        String expression = "'Gentile " + body.name() + "'";
        String message = parser.parseExpression(expression).getValue(new StandardEvaluationContext(), String.class);
        return Map.of("message", message);
    }

    public record GreetingRequest(String name) {}
}
