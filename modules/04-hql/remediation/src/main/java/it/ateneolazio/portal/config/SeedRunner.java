package it.ateneolazio.portal.config;

import it.ateneolazio.portal.model.Student;
import it.ateneolazio.portal.repository.StudentRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SeedRunner implements ApplicationRunner {

    private final StudentRepository repository;
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(10);

    public SeedRunner(StudentRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (repository.count() > 0) {
            return;
        }
        repository.saveAll(List.of(
                new Student("g.rossi", encoder.encode("Student!2024"), "Giulia Rossi", "g.rossi@studenti.ateneolazio.it", "INF100", "INF-2024", "CUSTOMER"),
                new Student("m.bianchi", encoder.encode("Student!2024"), "Marco Bianchi", "m.bianchi@studenti.ateneolazio.it", "INF101", "INF-2024", "CUSTOMER"),
                new Student("s.conti", encoder.encode("Student!2024"), "Sara Conti", "s.conti@studenti.ateneolazio.it", "MED200", "MED-2024", "CUSTOMER"),
                new Student("l.ferrari", encoder.encode("Student!2024"), "Luca Ferrari", "l.ferrari@studenti.ateneolazio.it", "MED201", "MED-2024", "CUSTOMER"),
                new Student("segreteria", encoder.encode("Staff!2024"), "Segreteria Studenti", "segreteria@ateneolazio.it", null, null, "STAFF"),
                new Student("admin", encoder.encode("Admin!Staging24"), "Giulia Ferri", "admin@ateneolazio.it", null, null, "ADMIN")
        ));
    }
}
