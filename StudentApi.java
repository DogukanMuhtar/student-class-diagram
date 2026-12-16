import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Simple REST-style API for the Student class (JDK only, no libraries).
 *
 *  GET    /students                           list all students
 *  GET    /students/{id}                      get one student
 *  POST   /students                           create   {"name","email","studentNumber"}
 *  PUT    /students/{id}                      update   {"name","email"}
 *  DELETE /students/{id}                      delete
 *  GET    /students/{id}/gpa                  calculate GPA
 *  POST   /students/{id}/enrollments          enroll   {"courseCode":"CSE201"}
 *  PUT    /students/{id}/enrollments/{code}   grade    {"grade":"AA"}
 *  GET    /courses                            list courses
 */
public class StudentApi {

    private static final Map<Integer, Student> students = new LinkedHashMap<>();
    private static final Map<String, Course> courses = new LinkedHashMap<>();
    private static int nextId = 100;

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;

        Department dept = new Department("Computer Engineering");
        Instructor inst = new Instructor(1, "Doğukan Muhtar", "dogukan.muhtar@uni.edu", "Assoc. Prof.");
        for (Course c : new Course[]{
                new Course("CSE201", "Object Oriented Programming", 4),
                new Course("CSE301", "Databases", 3)}) {
            c.assignInstructor(inst);
            dept.addCourse(c);
            courses.put(c.getCode(), c);
        }

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", StudentApi::handle);
        server.start();
        System.out.println("Student API running on http://localhost:" + port);
    }

    // ---------- routing ----------
    private static void handle(HttpExchange ex) throws IOException {
        try {
            String method = ex.getRequestMethod();
            String path = ex.getRequestURI().getPath().replaceAll("/+$", "");
            Matcher m;

            if (path.equals("/courses") && method.equals("GET")) {
                List<String> items = new ArrayList<>();
                for (Course c : courses.values()) items.add(courseJson(c));
                send(ex, 200, "[" + String.join(",", items) + "]");

            } else if (path.equals("/students")) {
                if (method.equals("GET")) {
                    List<String> items = new ArrayList<>();
                    for (Student s : students.values()) items.add(studentJson(s));
                    send(ex, 200, "[" + String.join(",", items) + "]");
                } else if (method.equals("POST")) {
                    createStudent(ex);
                } else notAllowed(ex);

            } else if ((m = Pattern.compile("/students/(\\d+)").matcher(path)).matches()) {
                Student s = students.get(Integer.parseInt(m.group(1)));
                if (s == null) { error(ex, 404, "Student not found"); return; }
                switch (method) {
                    case "GET" -> send(ex, 200, studentJson(s));
                    case "PUT" -> {
                        String body = body(ex);
                        String name = field(body, "name"), email = field(body, "email");
                        if (name != null) s.setName(name);
                        if (email != null) s.setEmail(email);
                        send(ex, 200, studentJson(s));
                    }
                    case "DELETE" -> { students.remove(s.getId()); send(ex, 204, ""); }
                    default -> notAllowed(ex);
                }

            } else if ((m = Pattern.compile("/students/(\\d+)/gpa").matcher(path)).matches()) {
                Student s = students.get(Integer.parseInt(m.group(1)));
                if (s == null) { error(ex, 404, "Student not found"); return; }
                if (!method.equals("GET")) { notAllowed(ex); return; }
                send(ex, 200, String.format(Locale.US, "{\"studentId\":%d,\"gpa\":%.2f}", s.getId(), s.calculateGPA()));

            } else if ((m = Pattern.compile("/students/(\\d+)/enrollments").matcher(path)).matches()) {
                Student s = students.get(Integer.parseInt(m.group(1)));
                if (s == null) { error(ex, 404, "Student not found"); return; }
                if (!method.equals("POST")) { notAllowed(ex); return; }
                String code = field(body(ex), "courseCode");
                Course c = code == null ? null : courses.get(code);
                if (c == null) { error(ex, 404, "Course not found"); return; }
                try {
                    s.enroll(c);
                    send(ex, 201, studentJson(s));
                } catch (IllegalStateException e) {
                    error(ex, 409, e.getMessage());
                }

            } else if ((m = Pattern.compile("/students/(\\d+)/enrollments/([A-Za-z0-9]+)").matcher(path)).matches()) {
                Student s = students.get(Integer.parseInt(m.group(1)));
                if (s == null) { error(ex, 404, "Student not found"); return; }
                if (!method.equals("PUT")) { notAllowed(ex); return; }
                Enrollment target = null;
                for (Enrollment e : s.getEnrollments())
                    if (e.getCourse().getCode().equals(m.group(2))) target = e;
                if (target == null) { error(ex, 404, "Student is not enrolled in " + m.group(2)); return; }
                try {
                    target.setGrade(Grade.valueOf(String.valueOf(field(body(ex), "grade")).toUpperCase()));
                } catch (IllegalArgumentException e) {
                    error(ex, 400, "Invalid grade. Use one of: AA, BA, BB, CB, CC, DC, DD, FF");
                    return;
                }
                send(ex, 200, studentJson(s));

            } else {
                error(ex, 404, "Not found");
            }
        } catch (Exception e) {
            error(ex, 500, "Server error: " + e.getMessage());
        }
    }

    private static void createStudent(HttpExchange ex) throws IOException {
        String body = body(ex);
        String name = field(body, "name"), email = field(body, "email"), no = field(body, "studentNumber");
        if (name == null || email == null || no == null) {
            error(ex, 400, "name, email and studentNumber are required");
            return;
        }
        Student s = new Student(nextId++, name, email, no);
        students.put(s.getId(), s);
        send(ex, 201, studentJson(s));
    }

    // ---------- JSON helpers ----------
    private static String studentJson(Student s) {
        List<String> enr = new ArrayList<>();
        for (Enrollment e : s.getEnrollments())
            enr.add("{\"courseCode\":" + q(e.getCourse().getCode())
                    + ",\"grade\":" + (e.getGrade() == null ? "null" : q(e.getGrade().name())) + "}");
        return "{\"id\":" + s.getId() + ",\"name\":" + q(s.getName()) + ",\"email\":" + q(s.getEmail())
                + ",\"studentNumber\":" + q(s.getStudentNumber())
                + ",\"enrollments\":[" + String.join(",", enr) + "]}";
    }

    private static String courseJson(Course c) {
        return "{\"code\":" + q(c.getCode()) + ",\"title\":" + q(c.getTitle()) + ",\"credits\":" + c.getCredits() + "}";
    }

    private static String q(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    /** Reads a string field from a flat JSON object. */
    private static String field(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(json);
        return m.find() ? m.group(1).replace("\\\"", "\"").replace("\\\\", "\\") : null;
    }

    private static String body(HttpExchange ex) throws IOException {
        return new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private static void error(HttpExchange ex, int code, String msg) throws IOException {
        send(ex, code, "{\"error\":" + q(msg) + "}");
    }

    private static void notAllowed(HttpExchange ex) throws IOException {
        error(ex, 405, "Method not allowed");
    }

    private static void send(HttpExchange ex, int code, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(code, code == 204 ? -1 : bytes.length);
        if (code != 204) ex.getResponseBody().write(bytes);
        ex.close();
    }
}
