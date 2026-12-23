import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter } from "react-router";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import AdminCoursesCreatePage from "main/pages/AdminCoursesCreatePage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import { schoolsFixtures } from "fixtures/schoolsFixtures";
import { vi } from "vitest";

const mockedNavigate = vi.fn();
vi.mock("react-router", async () => {
  const originalModule = await vi.importActual("react-router");
  return {
    __esModule: true,
    ...originalModule,
    Navigate: (x) => {
      mockedNavigate(x);
      return null;
    },
  };
});

const mockToast = vi.fn();
vi.mock("react-toastify", async () => {
  const originalModule = await vi.importActual("react-toastify");
  return {
    __esModule: true,
    ...originalModule,
    toast: (x) => mockToast(x),
  };
});

describe("AdminCreateGamePage tests", () => {
  const axiosMock = new AxiosMockAdapter(axios);
  const queryClient = new QueryClient();

  beforeEach(() => {
    axiosMock.reset();
    axiosMock.resetHistory();
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.userOnly);
    axiosMock
      .onGet("/api/systemInfo")
      .reply(200, systemInfoFixtures.showingNeither);
    axiosMock
      .onGet("/api/course/schools")
      .reply(200, schoolsFixtures.activeSchools);
  });

  test("renders without crashing", async () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminCoursesCreatePage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByText("Create Course")).toBeInTheDocument();
  });

  test.each([
    ["/admin/createcourses", "/admin/listcourses"],
    ["/instructor/createcourses", "/instructor/listcourses"],
  ])(
    "When you fill in form at %s and click submit, the right things happens, and it goes back to %s (#500)",
    async (start, end) => {
      axiosMock.onPost("/api/course").reply(200, {
        id: 5,
        code: "CS154",
        name: "Computer Science 154",
        term: "f26",
      });

      render(
        <QueryClientProvider client={queryClient}>
          <MemoryRouter initialEntries={[start]}>
            <AdminCoursesCreatePage />
          </MemoryRouter>
        </QueryClientProvider>,
      );

      expect(await screen.findByText("Create Course")).toBeInTheDocument();

      const courseCodeField = screen.getByLabelText(
        "Course Code (e.g. 'CHEM 123' or 'INT 94MW')",
      );
      const courseNameField = screen.getByLabelText("Name");
      const courseTermField = screen.getByLabelText("Term");
      const courseSchoolField = await screen.findByLabelText("School");
      const button = screen.getByTestId("CoursesForm-submit");

      fireEvent.change(courseCodeField, { target: { value: "CS154" } });
      fireEvent.change(courseNameField, {
        target: { value: "Computer Science 154" },
      });
      fireEvent.change(courseTermField, { target: { value: "f26" } });
      fireEvent.change(courseSchoolField, { target: { value: "UCSB" } });
      fireEvent.click(button);

      await waitFor(() => expect(axiosMock.history.post.length).toBe(1));

      const expectedCourse = {
        code: "CS154",
        name: "Computer Science 154",
        term: "f26",
        school: "UCSB",
      };

      expect(axiosMock.history.post[0].data).toEqual(
        JSON.stringify(expectedCourse),
      );

      expect(mockToast).toBeCalledWith(
        <div>
          Course successfully created!
          <br />
          id: 5
          <br />
          code: CS154
          <br />
          name: Computer Science 154
          <br />
          term: f26
        </div>,
      );

      expect(mockedNavigate).toBeCalledWith({ to: end });
    },
  );
});
