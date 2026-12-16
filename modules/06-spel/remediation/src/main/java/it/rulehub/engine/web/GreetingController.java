package it.rulehub.engine.web;

import it.rulehub.engine.security.AuthInterceptor;
import it.rulehub.engine.security.SessionUser;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.Expression;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.SimpleEvaluationContext;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class GreetingController {

    private final Expression greeting = new SpelExpressionParser().parseExpression("'Gentile ' + #name");

    @PostMapping("/greetings")
    public Map<String, String> greet(
            @RequestBody GreetingRequest body,
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {

        if (body == null || body.name() == null || body.name().isBlank()) {
            throw new InvalidRequestException("Nome richiesto");
        }

        // Il nome e' una variabile: non viene mai interpretato come codice SpEL.
        EvaluationContext context = SimpleEvaluationContext.forReadOnlyDataBinding().build();
        context.setVariable("name", body.name());
        String message = greeting.getValue(context, String.class);
        return Map.of("message", message);
    }

    public record GreetingRequest(String name) {}
}
