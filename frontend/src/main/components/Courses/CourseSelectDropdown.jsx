import { Form } from "react-bootstrap";
import { useBackend } from "main/utils/useBackend";

// A dropdown for selecting a Course, backed by coursesUrl (by default
// /api/course/all; forms that link something to a course use
// /api/course/managed, the courses the user may manage, see #438), with the
// request parameters coursesParams (in the instructor view, ownOnly, #500).
// When includeNoCourseOption is true, a "No Course" option is added at the
// top, and the field is optional; its value is submitted as null (see
// issue #251).
// If initialValue is a course that is not in the list, it is kept as an
// option, so that saving the form does not change it without the user
// choosing to.
function CourseSelectDropdown({
  formName = "courseId",
  displayName = "Course",
  initialValue,
  register,
  includeNoCourseOption = false,
  testIdPrefix = "CourseSelectDropdown",
  coursesUrl = "/api/course/all",
  coursesParams = {},
}) {
  // Stryker disable all
  const { data: courses } = useBackend([coursesUrl, coursesParams], {
    method: "GET",
    url: coursesUrl,
    params: coursesParams,
  });
  // Stryker restore all

  const initialCourseIsUnlisted =
    initialValue != null &&
    Array.isArray(courses) &&
    !courses.some((course) => course.id === initialValue);

  return (
    <Form.Group className="mb-3">
      <Form.Label htmlFor={formName}>{displayName}</Form.Label>
      {Array.isArray(courses) && (
        <Form.Select
          data-testid={`${testIdPrefix}-${formName}`}
          id={formName}
          {...register(formName, {
            required: includeNoCourseOption ? false : "Course is required.",
            // "" is No Course; null is the starting value of a form for
            // something in no course, and Number(null) would make it course 0
            setValueAs: (value) =>
              value === "" || value === null ? null : Number(value),
          })}
          /* Stryker disable next-line StringLiteral : no option has either value, so the browser selects the first option either way */
          defaultValue={initialValue ?? ""}
        >
          {includeNoCourseOption && (
            <option value="" data-testid={`${testIdPrefix}-${formName}-none`}>
              No Course
            </option>
          )}
          {initialCourseIsUnlisted && (
            <option
              value={initialValue}
              data-testid={`${testIdPrefix}-${formName}-current`}
            >
              Current course (id {initialValue})
            </option>
          )}
          {courses.map((course) => (
            <option
              key={course.id}
              value={course.id}
              data-testid={`${testIdPrefix}-${formName}-${course.id}`}
            >
              {course.code} - {course.name} ({course.term})
            </option>
          ))}
        </Form.Select>
      )}
    </Form.Group>
  );
}

export default CourseSelectDropdown;
