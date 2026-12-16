# Student Management – Design to Code, Tests and HTTP API

Java implementation of a student class diagram, with JUnit 5 test cases and a simple HTTP API for the `Student` class.

**Author:** Doğukan Muhtar (Student No: 20222017)
**Course:** Software Engineering

## Class diagram

```mermaid
classDiagram
    class Person {
        <<abstract>>
        -int id
        -String name
        -String email
        +getRole() String
    }
    class Student {
        -String studentNumber
        +enroll(Course) Enrollment
        +calculateGPA() double
        +getRole() String
    }
    class Instructor {
        -String title
        +getRole() String
    }
    class Course {
        -String code
        -String title
        -int credits
        +assignInstructor(Instructor)
    }
    class Enrollment {
        -Grade grade
        +setGrade(Grade)
    }
    class Department {
        -String name
        +addStudent(Student)
        +addCourse(Course)
    }
    class Grade {
        <<enumeration>>
        AA BA BB CB CC DC DD FF
    }

    Person <|-- Student
    Person <|-- Instructor
    Student "1" --> "*" Enrollment
    Course "1" --> "*" Enrollment
    Instructor "1" --> "*" Course : teaches
    Department "1" o-- "*" Student
    Department "1" o-- "*" Course
    Enrollment --> Grade
```

| Concept | Implementation |
|---|---|
| Generalization | `Student` and `Instructor` extend the abstract class `Person` |
| Association class | `Enrollment` links `Student` and `Course` and holds the `Grade` |
| Aggregation | `Department` holds its students and courses |
| Enumeration | `Grade` (AA = 4.0 … FF = 0.0) |

## Project structure

| File | Description |
|---|---|
| `Person.java`, `Student.java`, `Instructor.java` | Person hierarchy |
| `Course.java`, `Enrollment.java`, `Department.java`, `Grade.java` | Domain classes |
| `Main.java` | Console demo |
| `StudentTest.java` | JUnit 5 test cases for `Student` |
| `StudentApi.java` | Simple HTTP API (JDK only, no libraries) |

## Build and run

Requires JDK 17 or newer (developed and tested with JDK 21). Put all `.java` files in one folder.

```bash
javac *.java        # compile (StudentTest.java needs JUnit on the classpath, see below)
java Main           # console demo
java StudentApi     # start the API on http://localhost:8080
java StudentApi 9090   # optional: use another port
```

> `javac *.java` also compiles `StudentTest.java`, so JUnit must be on the classpath. To build without tests, list the files:
> `javac Grade.java Person.java Student.java Instructor.java Course.java Enrollment.java Department.java Main.java StudentApi.java`

## HTTP API

Base URL: `http://localhost:8080`. Requests and responses are JSON. Data is kept in memory and is lost when the server stops. Two courses (`CSE201`, `CSE301`) are available at startup.

| Method | Path | Description | Success | Errors |
|---|---|---|---|---|
| GET | `/students` | List all students | 200 | |
| GET | `/students/{id}` | Get one student | 200 | 404 |
| POST | `/students` | Create a student: `{"name","email","studentNumber"}` | 201 | 400 |
| PUT | `/students/{id}` | Update `name` and/or `email` | 200 | 404 |
| DELETE | `/students/{id}` | Delete a student | 204 | 404 |
| POST | `/students/{id}/enrollments` | Enroll: `{"courseCode":"CSE201"}` | 201 | 404, 409 (already enrolled) |
| PUT | `/students/{id}/enrollments/{code}` | Set grade: `{"grade":"AA"}` | 200 | 400 (invalid grade), 404 |
| GET | `/students/{id}/gpa` | Credit-weighted GPA | 200 | 404 |
| GET | `/courses` | List courses | 200 | |

Student ids are assigned automatically, starting at 100.

### Example session

```bash
# create a student (gets id 100)
curl -X POST localhost:8080/students \
  -d '{"name":"Doğukan Muhtar","email":"dogukan.muhtar@uni.edu","studentNumber":"20222017"}'

# enroll in two courses
curl -X POST localhost:8080/students/100/enrollments -d '{"courseCode":"CSE201"}'
curl -X POST localhost:8080/students/100/enrollments -d '{"courseCode":"CSE301"}'

# enrolling again in the same course -> 409
curl -X POST localhost:8080/students/100/enrollments -d '{"courseCode":"CSE201"}'

# set grades and get the GPA
curl -X PUT localhost:8080/students/100/enrollments/CSE201 -d '{"grade":"AA"}'
curl -X PUT localhost:8080/students/100/enrollments/CSE301 -d '{"grade":"BB"}'
curl localhost:8080/students/100/gpa        # {"studentId":100,"gpa":3.57}
```

## Tests

`StudentTest.java` contains 17 test cases (TC-01 … TC-17) for the `Student` class, written with JUnit 5 and designed with equivalence partitioning, boundary value analysis and special-case checks. They cover construction, `enroll()`, duplicate enrollment, credit-weighted `calculateGPA()`, boundary grades and the `Department` link. The full test case table is in the assignment document.

Run with JUnit 5, for example with the console launcher. Download `junit-platform-console-standalone-<version>.jar` from Maven Central (`org.junit.platform:junit-platform-console-standalone`), put it in the project folder, then compile and run:

```bash
javac -cp junit-platform-console-standalone-<version>.jar *.java
java -jar junit-platform-console-standalone-<version>.jar execute --class-path . --scan-class-path
```

Or add JUnit 5 (`org.junit.jupiter:junit-jupiter`) to a Maven or Gradle project.

### Known defects

15 test cases pass and 2 are skipped. The skipped ones, TC-16 and TC-17, describe defects in `Student.enroll()` and are marked `@Disabled` so the suite stays green (JUnit reports them as "skipped", not "failed"). When enabled, both fail:

1. `enroll(null)` throws a `NullPointerException` instead of rejecting the input with an `IllegalArgumentException`.
2. `enroll(null)` first adds an `Enrollment` with a `null` course to the student's list, so every later `enroll()` call fails with a `NullPointerException`.

Suggested fix: validate `course != null` at the start of `enroll()`, and add the enrollment to the student's list only after `course.addEnrollment(...)` succeeded.
