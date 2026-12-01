import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StudentTest {

    private Student student;
    private Course oop;
    private Course db;

    @BeforeEach
    void setUp() {
        student = new Student(100, "Test Student", "test@uni.edu", "2024001");
        oop = new Course("CSE201", "Object Oriented Programming", 4);
        db = new Course("CSE301", "Databases", 3);
    }

    @Test
    void constructorSetsInheritedAndOwnFields() {
        assertEquals(100, student.getId());
        assertEquals("Test Student", student.getName());
        assertEquals("test@uni.edu", student.getEmail());
        assertEquals("2024001", student.getStudentNumber());
        assertTrue(student.getEnrollments().isEmpty());
    }

    @Test
    void roleIsStudent() {
        assertEquals("Student", student.getRole());
        assertTrue(student.toString().startsWith("Student[id=100"));
    }

    @Test
    void enrollCreatesEnrollmentLinkedOnBothSides() {
        Enrollment e = student.enroll(oop);

        assertSame(student, e.getStudent());
        assertSame(oop, e.getCourse());
        assertNull(e.getGrade());
        assertEquals(1, student.getEnrollments().size());
        assertEquals(1, oop.getEnrollments().size());
    }

    @Test
    void enrollingTwiceInSameCourseThrows() {
        student.enroll(oop);
        IllegalStateException ex =
                assertThrows(IllegalStateException.class, () -> student.enroll(oop));
        assertTrue(ex.getMessage().contains("CSE201"));
        assertEquals(1, student.getEnrollments().size());
    }

    @Test
    void gpaIsZeroWhenNoGradedCourses() {
        assertEquals(0.0, student.calculateGPA(), 1e-9);
        student.enroll(oop); // enrolled but not graded
        assertEquals(0.0, student.calculateGPA(), 1e-9);
    }

    @Test
    void gpaIsCreditWeighted() {
        student.enroll(oop).setGrade(Grade.AA); // 4.0 * 4 = 16
        student.enroll(db).setGrade(Grade.BB);  // 3.0 * 3 = 9
        assertEquals(25.0 / 7.0, student.calculateGPA(), 1e-9); // ~3.57
    }

    @Test
    void gpaIgnoresUngradedCourses() {
        student.enroll(oop).setGrade(Grade.BA); // 3.5
        student.enroll(db);                     // not graded
        assertEquals(3.5, student.calculateGPA(), 1e-9);
    }

    @Test
    void failingGradeLowersGpa() {
        student.enroll(oop).setGrade(Grade.AA); // 16
        student.enroll(db).setGrade(Grade.FF);  // 0
        assertEquals(16.0 / 7.0, student.calculateGPA(), 1e-9);
    }

    @Test
    void addingStudentToDepartmentSetsDepartment() {
        Department dept = new Department("Computer Engineering");
        dept.addStudent(student);
        assertSame(dept, student.getDepartment());
        assertTrue(dept.getStudents().contains(student));
    }
}
