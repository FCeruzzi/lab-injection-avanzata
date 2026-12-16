package it.pingdesk.netops.web;

import it.pingdesk.netops.security.AuthInterceptor;
import it.pingdesk.netops.security.SessionUser;
import org.springframework.web.bind.annotation.*;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api")
public class DiagnosticsController {

    // Solo hostname/IP: lettere, cifre, punto e trattino. Nessuno spazio o metacarattere di shell.
    private static final Pattern HOST = Pattern.compile("^[A-Za-z0-9.-]{1,253}$");

    // CORRETTO: l'host e' validato con una allowlist di caratteri e il comando e'
    // eseguito senza shell, passando gli argomenti come array. L'input e' quindi
    // sempre un singolo argomento di "ping", mai interpretabile come comando.
    @GetMapping("/ping")
    public Map<String, Object> ping(
            @RequestParam String host,
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) throws Exception {

        if (!HOST.matcher(host).matches()) {
            throw new InvalidRequestException("Host non valido");
        }

        boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
        String countFlag = windows ? "-n" : "-c";

        ProcessBuilder pb = new ProcessBuilder("ping", countFlag, "1", host);
        pb.redirectErrorStream(true);

        Process process = pb.start();
        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                output.append(line).append('\n');
            }
        }
        process.waitFor(5, TimeUnit.SECONDS);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("host", host);
        result.put("output", output.toString());
        return result;
    }
}
