package it.ateneolazio.portal.web;

import it.ateneolazio.portal.model.Student;
import it.ateneolazio.portal.repository.StudentRepository;
import it.ateneolazio.portal.security.AuthInterceptor;
import it.ateneolazio.portal.security.SessionUser;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class StudentController {

    private final StudentRepository repository;

    @PersistenceContext
    private EntityManager em;

    public StudentController(StudentRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/auth/me")
    public SessionUser me(@RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser session) {
        return session;
    }

    @PostMapping("/auth/login")
    @Transactional(readOnly = true)
    public SessionUser login(@RequestBody LoginRequest body, HttpServletRequest request) {
        if (body == null || body.username() == null || body.password() == null) {
            throw new InvalidRequestException("Username e password richiesti");
        }
        Student student = repository.findByUsername(body.username())
                .orElseThrow(() -> new InvalidRequestException("Credenziali non valide"));
        if (!BCrypt.checkpw(body.password(), student.getPasswordHash())) {
            throw new InvalidRequestException("Credenziali non valide");
        }
        SessionUser sessionUser = new SessionUser(student.getId(), student.getUsername(), student.getFullName(), student.getRole(), null);
        request.getSession(true).setAttribute(SessionUser.SESSION_KEY, sessionUser);
        return sessionUser;
    }

    @PostMapping("/auth/logout")
    public void logout(HttpServletRequest request) {
        if (request.getSession(false) != null) {
            request.getSession(false).invalidate();
        }
    }

    // VULNERABILE: il valore "q" (e il corso) sono concatenati direttamente nel
    // testo HQL. Un payload puo' riscrivere la clausola WHERE ed estrarre tutti
    // gli studenti, fuori dallo scope del proprio corso.
    @GetMapping("/classmates")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> classmates(
            @RequestParam(required = false, defaultValue = "") String q,
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {

        Student self = repository.findByUsername(user.username())
                .orElseThrow(() -> new InvalidRequestException("Utente non trovato"));

        String hql;
        if (user.isStaff()) {
            hql = "SELECT s FROM Student s WHERE s.fullName LIKE '%" + q + "%' ORDER BY s.id";
        } else {
            hql = "SELECT s FROM Student s WHERE s.course = '" + self.getCourse()
                    + "' AND s.fullName LIKE '%" + q + "%' ORDER BY s.id";
        }
        return em.createQuery(hql, Student.class).getResultList().stream().map(this::view).toList();
    }

    private Map<String, Object> view(Student s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("fullName", s.getFullName());
        m.put("email", s.getEmail());
        m.put("matricola", s.getMatricola());
        m.put("course", s.getCourse());
        return m;
    }

    public record LoginRequest(String username, String password) {}
}
