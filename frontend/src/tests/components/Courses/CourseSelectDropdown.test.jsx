import { render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import CourseSelectDropdown from "main/components/Courses/CourseSelectDropdown";
import { coursesFixtures } from "fixtures/coursesFixtures";
import { vi } from "vitest";

describe("CourseSelectDropdown tests", () => {
  const axiosMock = new AxiosMockAdapter(axios);

  beforeEach(() => {
    axiosMock.reset();
    axiosMock.onGet("/api/course/all").reply(200, coursesFixtures.threeCourses);
  });

  test("renders course options, without a No Course option by default", async () => {
    const register = vi.fn();

    render(
      <QueryClientProvider client={new QueryClient()}>
        <CourseSelectDropdown register={register} />
      </QueryClientProvider>,
    );

    await waitFor(() => {
      expect(
        screen.getByTestId("CourseSelectDropdown-courseId"),
      ).toBeInTheDocument();
    });

    expect(
      screen.getByTestId("CourseSelectDropdown-courseId-1"),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId("CourseSelectDropdown-courseId-2"),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId("CourseSelectDropdown-courseId-3"),
    ).toBeInTheDocument();
    expect(
      screen.queryByTestId("CourseSelectDropdown-courseId-none"),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId("CourseSelectDropdown-courseId-current"),
    ).not.toBeInTheDocument();

    expect(screen.getByText("Course")).toBeInTheDocument();

    expect(register).toHaveBeenCalledWith(
      "courseId",
      expect.objectContaining({ required: "Course is required." }),
    );
  });

  test("renders a No Course option when includeNoCourseOption is true", async () => {
    const register = vi.fn();

    render(
      <QueryClientProvider client={new QueryClient()}>
        <CourseSelectDropdown register={register} includeNoCourseOption />
      </QueryClientProvider>,
    );

    await waitFor(() => {
      expect(
        screen.getByTestId("CourseSelectDropdown-courseId-none"),
      ).toBeInTheDocument();
    });

    expect(screen.getByText("No Course")).toBeInTheDocument();

    expect(register).toHaveBeenCalledWith(
      "courseId",
      expect.objectContaining({ required: false }),
    );
  });

  test("setValueAs converts an empty string or null to null and a numeric string to a Number", async () => {
    const register = vi.fn();

    render(
      <QueryClientProvider client={new QueryClient()}>
        <CourseSelectDropdown register={register} includeNoCourseOption />
      </QueryClientProvider>,
    );

    await waitFor(() => {
      expect(register).toHaveBeenCalled();
    });

    const { setValueAs } = register.mock.calls[0][1];
    expect(setValueAs("")).toBeNull();
    // react-hook-form passes a null default value through setValueAs too
    expect(setValueAs(null)).toBeNull();
    expect(setValueAs("2")).toBe(2);
  });

  test("supports overriding the formName, displayName, and testIdPrefix", async () => {
    const register = vi.fn();

    render(
      <QueryClientProvider client={new QueryClient()}>
        <CourseSelectDropdown
          register={register}
          formName="staffCourseId"
          displayName="Staff Course"
          testIdPrefix="StaffForm"
          includeNoCourseOption
        />
      </QueryClientProvider>,
    );

    expect(await screen.findByText("Staff Course")).toBeInTheDocument();
    expect(
      screen.getByTestId("StaffForm-staffCourseId-none"),
    ).toBeInTheDocument();
  });

  test("lists the courses from coursesUrl when it is given", async () => {
    axiosMock
      .onGet("/api/course/managed")
      .reply(200, [coursesFixtures.threeCourses[1]]);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <CourseSelectDropdown
          register={vi.fn()}
          coursesUrl="/api/course/managed"
        />
      </QueryClientProvider>,
    );

    expect(
      await screen.findByTestId("CourseSelectDropdown-courseId-2"),
    ).toBeInTheDocument();
    expect(
      screen.queryByTestId("CourseSelectDropdown-courseId-1"),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId("CourseSelectDropdown-courseId-3"),
    ).not.toBeInTheDocument();
  });

  test("selects the initial course when it is in the list", async () => {
    render(
      <QueryClientProvider client={new QueryClient()}>
        <CourseSelectDropdown
          register={vi.fn()}
          initialValue={2}
          includeNoCourseOption
        />
      </QueryClientProvider>,
    );

    expect(
      await screen.findByTestId("CourseSelectDropdown-courseId"),
    ).toHaveValue("2");
    expect(
      screen.queryByTestId("CourseSelectDropdown-courseId-current"),
    ).not.toBeInTheDocument();
  });

  test("keeps an initial course that is not in the list as an option", async () => {
    render(
      <QueryClientProvider client={new QueryClient()}>
        <CourseSelectDropdown
          register={vi.fn()}
          initialValue={7}
          includeNoCourseOption
        />
      </QueryClientProvider>,
    );

    expect(
      await screen.findByTestId("CourseSelectDropdown-courseId"),
    ).toHaveValue("7");
    const current = screen.getByTestId("CourseSelectDropdown-courseId-current");
    expect(current).toHaveTextContent("Current course (id 7)");
    expect(current).toHaveValue("7");
  });

  test("adds no current course option when the initial value is null", async () => {
    render(
      <QueryClientProvider client={new QueryClient()}>
        <CourseSelectDropdown
          register={vi.fn()}
          initialValue={null}
          includeNoCourseOption
        />
      </QueryClientProvider>,
    );

    expect(
      await screen.findByTestId("CourseSelectDropdown-courseId"),
    ).toHaveValue("");
    expect(
      screen.queryByTestId("CourseSelectDropdown-courseId-current"),
    ).not.toBeInTheDocument();
  });
});
