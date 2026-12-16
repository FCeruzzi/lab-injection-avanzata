package it.ateneolazio.portal.web;

import it.ateneolazio.portal.model.Student;
import it.ateneolazio.portal.repository.StudentRepository;
import it.ateneolazio.portal.security.AuthInterceptor;
import it.ateneolazio.portal.security.SessionUser;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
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

    private static final int MAX_QUERY_LENGTH = 64;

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

    // CORRETTO: query HQL parametrizzata. Il valore di ricerca e' passato come
    // parametro (mai concatenato), con escape dei metacaratteri LIKE; lo scope
    // del corso e' imposto lato server come parametro.
    @GetMapping("/classmates")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> classmates(
            @RequestParam(required = false, defaultValue = "") String q,
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {

        if (q.length() > MAX_QUERY_LENGTH) {
            throw new InvalidRequestException("Parametro di ricerca troppo lungo");
        }

        Student self = repository.findByUsername(user.username())
                .orElseThrow(() -> new InvalidRequestException("Utente non trovato"));

        TypedQuery<Student> query;
        if (user.isStaff()) {
            query = em.createQuery(
                    "SELECT s FROM Student s WHERE s.fullName LIKE :name ESCAPE '\\' ORDER BY s.id", Student.class);
        } else {
            query = em.createQuery(
                    "SELECT s FROM Student s WHERE s.course = :course AND s.fullName LIKE :name ESCAPE '\\' ORDER BY s.id", Student.class);
            query.setParameter("course", self.getCourse());
        }
        query.setParameter("name", "%" + escapeLike(q) + "%");

        return query.getResultList().stream().map(this::view).toList();
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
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
