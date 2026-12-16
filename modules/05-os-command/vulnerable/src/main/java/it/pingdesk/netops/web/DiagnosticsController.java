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

@RestController
@RequestMapping("/api")
public class DiagnosticsController {

    // VULNERABILE: l'host fornito dall'utente viene concatenato in un comando
    // eseguito tramite shell (sh -c / cmd /c). Metacaratteri come | ; && fanno
    // eseguire comandi aggiuntivi (OS command injection).
    @GetMapping("/ping")
    public Map<String, Object> ping(
            @RequestParam String host,
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) throws Exception {

        boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
        String command = windows ? "ping -n 1 " + host : "ping -c 1 " + host;

        ProcessBuilder pb = windows
                ? new ProcessBuilder("cmd.exe", "/c", command)
                : new ProcessBuilder("/bin/sh", "-c", command);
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
