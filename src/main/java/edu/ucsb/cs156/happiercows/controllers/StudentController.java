package edu.ucsb.cs156.happiercows.controllers;

import edu.ucsb.cs156.happiercows.entities.Student;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.helpers.StudentCsvFormat;
import edu.ucsb.cs156.happiercows.models.CsvUploadResult;
import edu.ucsb.cs156.happiercows.models.StudentDTO;
import edu.ucsb.cs156.happiercows.models.StudentWithLastLogin;
import edu.ucsb.cs156.happiercows.repositories.StudentRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.services.CourseAccessService;
import edu.ucsb.cs156.happiercows.utilities.CanonicalFormConverter;
import edu.ucsb.cs156.happiercows.utilities.PacificTimeUtils;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

@Slf4j
@Tag(name = "Student")
@RequestMapping("/api/student")
@RestController
public class StudentController extends ApiController {
    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CourseAccessService courseAccessService;

    // The rosters of every course, so for admins only
    @Operation(summary = "List all roster students")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @GetMapping("/all")
    public Iterable<Student> allStudents() {
        return studentRepository.findAll();
    }

    @Operation(summary = "List the roster students for a single course, including each student's last login (null if the student has never logged in)")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_INSTRUCTOR')")
    @GetMapping("/course/{courseId}")
    public Iterable<StudentWithLastLogin> studentsForCourse(
            @Parameter(name = "courseId") @PathVariable Long courseId) {
        courseAccessService.checkCanManageCourse(getCurrentUser(), courseId);
        List<StudentWithLastLogin> result = new ArrayList<>();
        for (Student student : studentRepository.findByCourseId(courseId)) {
            Optional<User> user = userRepository.findByEmail(student.getEmail());
            LocalDateTime lastLoginDateTime = user
                    .map(u -> LocalDateTime.ofInstant(u.getLastOnline(), PacificTimeUtils.ZONE))
                    .orElse(null);

            result.add(StudentWithLastLogin.builder()
                    .id(student.getId())
                    .lastName(student.getLastName())
                    .firstMiddleName(student.getFirstMiddleName())
                    .email(student.getEmail())
                    .perm(student.getPerm())
                    .courseId(student.getCourseId())
                    .lastLoginDateTime(lastLoginDateTime)
                    .build());
        }
        return result;
    }

    @Operation(summary = "Get a roster student by id")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_INSTRUCTOR')")
    @GetMapping("/{id}")
    public Student getStudentById(
            @Parameter(name = "id") @PathVariable Long id) {
        return findStudentToManage(id);
    }

    @Operation(summary = "Add a roster student to a course")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_INSTRUCTOR')")
    @PostMapping("")
    public Student postStudent(
            @Parameter(name = "student") @RequestBody StudentDTO studentDTO) {
        courseAccessService.checkCanManageCourse(getCurrentUser(), studentDTO.getCourseId());
        return studentRepository.save(studentDTO.toStudent());
    }

    @Operation(summary = "Update a single roster student")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_INSTRUCTOR')")
    @PutMapping("/{id}")
    public Student updateStudent(
            @Parameter(name = "id") @PathVariable Long id, @RequestBody StudentDTO studentDTO) {
        Student student = findStudentToManage(id);
        // and the course they would be moved to
        courseAccessService.checkCanManageCourse(getCurrentUser(), studentDTO.getCourseId());

        student.setLastName(studentDTO.getLastName());
        student.setFirstMiddleName(studentDTO.getFirstMiddleName());
        student.setEmail(CanonicalFormConverter.convertToValidEmail(studentDTO.getEmail()));
        student.setPerm(studentDTO.getPerm());
        student.setCourseId(studentDTO.getCourseId());

        studentRepository.save(student);

        return student;
    }

    @Operation(summary = "Remove a roster student from a course")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_INSTRUCTOR')")
    @DeleteMapping("/{id}")
    public Object deleteStudent(
            @Parameter(name = "id") @PathVariable Long id) {
        Student student = findStudentToManage(id);

        studentRepository.delete(student);
        return genericMessage("Student with id %s deleted".formatted(id));
    }

    /**
     * Bulk-adds roster students to a course from an uploaded CSV file. The
     * CSV's header row is used to auto-detect which school's roster export
     * format it is (see {@link StudentCsvFormat}); rows whose email is
     * already on the course roster are skipped rather than duplicated.
     *
     * @param courseId the course to add the students to
     * @param file the uploaded CSV file
     * @return a summary of how many students were created, and which emails
     *         were skipped as already-on-roster
     */
    @Operation(summary = "Upload a CSV file of roster students for a course")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_INSTRUCTOR')")
    @PostMapping(value = "/upload/csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CsvUploadResult uploadStudentsCsv(
            @Parameter(name = "courseId") @RequestParam Long courseId,
            @Parameter(name = "file") @RequestParam("file") MultipartFile file) throws IOException {
        courseAccessService.checkCanManageCourse(getCurrentUser(), courseId);

        List<CSVRecord> records;
        try (CSVParser parser = CSVFormat.DEFAULT.parse(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            records = parser.getRecords();
        }

        if (records.isEmpty()) {
            throw new IllegalArgumentException("CSV file is empty");
        }

        Iterator<CSVRecord> rows = records.iterator();

        List<String> headerValues = new ArrayList<>();
        for (String value : rows.next()) {
            headerValues.add(value);
        }

        StudentCsvFormat format = StudentCsvFormat.detect(headerValues);
        if (format == null) {
            throw new IllegalArgumentException("Unrecognized CSV header format");
        }

        int created = 0;
        List<String> skippedEmails = new ArrayList<>();

        while (rows.hasNext()) {
            CSVRecord row = rows.next();
            if (row.size() != format.getHeaders().size()) {
                throw new IllegalArgumentException(
                        "Row %d does not have the expected number of columns".formatted(row.getRecordNumber()));
            }

            Student student = format.toStudent(row, courseId);

            if (studentRepository.findByCourseIdAndEmail(courseId, student.getEmail()).iterator().hasNext()) {
                skippedEmails.add(student.getEmail());
                continue;
            }

            studentRepository.save(student);
            created++;
        }

        return CsvUploadResult.builder()
                .created(created)
                .skippedEmails(skippedEmails)
                .build();
    }

    /**
     * Returns the student with this id, if the current user may manage the
     * course that the student is in.
     */
    private Student findStudentToManage(Long id) {
        Student student = studentRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(Student.class, id));
        courseAccessService.checkCanManageCourse(getCurrentUser(), student.getCourseId());
        return student;
    }
}
