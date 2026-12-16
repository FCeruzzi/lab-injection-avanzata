package it.fitpulse.members.store;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Collezione documentale in memoria che valuta filtri in stile MongoDB.
 * Nessun server o binario esterno: i documenti sono mappe e il filtro e' una
 * mappa con la stessa semantica di un query document Mongo (uguaglianza e
 * operatori come $ne, $gt, $in, $regex, $or). Serve a riprodurre in modo
 * fedele - e self-contained - il comportamento di una query injection NoSQL.
 */
public class MongoLikeCollection {

    private final List<Map<String, Object>> documents = new ArrayList<>();

    public MongoLikeCollection(List<Map<String, Object>> seed) {
        for (Map<String, Object> doc : seed) {
            documents.add(new LinkedHashMap<>(doc));
        }
    }

    public List<Map<String, Object>> find(Map<String, Object> filter) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> doc : documents) {
            if (matches(doc, filter)) {
                out.add(new LinkedHashMap<>(doc));
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private boolean matches(Map<String, Object> doc, Map<String, Object> filter) {
        if (filter == null || filter.isEmpty()) {
            return true;
        }
        for (Map.Entry<String, Object> cond : filter.entrySet()) {
            String key = cond.getKey();
            Object expected = cond.getValue();
            if ("$or".equals(key)) {
                if (!anyMatch(doc, (List<Object>) expected)) {
                    return false;
                }
            } else if ("$and".equals(key)) {
                if (!allMatch(doc, (List<Object>) expected)) {
                    return false;
                }
            } else if (expected instanceof Map<?, ?> operators) {
                if (!matchesOperators(doc.get(key), (Map<String, Object>) operators)) {
                    return false;
                }
            } else if (!scalarEquals(doc.get(key), expected)) {
                return false;
            }
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    private boolean anyMatch(Map<String, Object> doc, List<Object> clauses) {
        for (Object clause : clauses) {
            if (clause instanceof Map<?, ?> m && matches(doc, (Map<String, Object>) m)) {
                return true;
            }
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private boolean allMatch(Map<String, Object> doc, List<Object> clauses) {
        for (Object clause : clauses) {
            if (!(clause instanceof Map<?, ?> m) || !matches(doc, (Map<String, Object>) m)) {
                return false;
            }
        }
        return true;
    }

    private boolean matchesOperators(Object fieldValue, Map<String, Object> operators) {
        String regex = null;
        String regexOptions = "";
        for (Map.Entry<String, Object> op : operators.entrySet()) {
            String name = op.getKey();
            Object value = op.getValue();
            switch (name) {
                case "$eq" -> { if (!scalarEquals(fieldValue, value)) return false; }
                case "$ne" -> { if (scalarEquals(fieldValue, value)) return false; }
                case "$gt" -> { if (compare(fieldValue, value) <= 0) return false; }
                case "$gte" -> { if (compare(fieldValue, value) < 0) return false; }
                case "$lt" -> { if (compare(fieldValue, value) >= 0) return false; }
                case "$lte" -> { if (compare(fieldValue, value) > 0) return false; }
                case "$in" -> { if (!inList(fieldValue, value)) return false; }
                case "$nin" -> { if (inList(fieldValue, value)) return false; }
                case "$exists" -> { if (Boolean.TRUE.equals(value) == (fieldValue == null)) return false; }
                case "$regex" -> regex = String.valueOf(value);
                case "$options" -> regexOptions = String.valueOf(value);
                default -> { return false; }
            }
        }
        if (regex != null) {
            int flags = regexOptions.contains("i") ? Pattern.CASE_INSENSITIVE : 0;
            if (fieldValue == null) {
                return false;
            }
            return Pattern.compile(regex, flags).matcher(String.valueOf(fieldValue)).find();
        }
        return true;
    }

    private boolean inList(Object fieldValue, Object listValue) {
        if (!(listValue instanceof List<?> list)) {
            return false;
        }
        for (Object candidate : list) {
            if (scalarEquals(fieldValue, candidate)) {
                return true;
            }
        }
        return false;
    }

    private boolean scalarEquals(Object a, Object b) {
        if (a instanceof Number na && b instanceof Number nb) {
            return Double.compare(na.doubleValue(), nb.doubleValue()) == 0;
        }
        return Objects.equals(a, b);
    }

    private int compare(Object a, Object b) {
        if (a instanceof Number na && b instanceof Number nb) {
            return Double.compare(na.doubleValue(), nb.doubleValue());
        }
        if (a == null || b == null) {
            return a == null ? -1 : 1;
        }
        return String.valueOf(a).compareTo(String.valueOf(b));
    }
}
