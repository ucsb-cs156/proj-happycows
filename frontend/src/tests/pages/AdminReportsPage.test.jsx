import { render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter } from "react-router";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import AdminReportsPage from "main/pages/AdminReportsPage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import reportFixtures from "fixtures/reportFixtures";
import { vi } from "vitest";

const mockedNavigate = vi.fn();

vi.mock("react-router", async () => ({
  ...(await vi.importActual("react-router")),
  useNavigate: () => mockedNavigate,
}));

describe("AdminReportsPage tests", () => {
  const axiosMock = new AxiosMockAdapter(axios);

  const setupAdminUser = () => {
    axiosMock.reset();
    axiosMock.resetHistory();
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.adminUser);
    axiosMock
      .onGet("/api/systemInfo")
      .reply(200, systemInfoFixtures.showingNeither);
  };

  test("renders correctly for admin user", async () => {
    setupAdminUser();
    const queryClient = new QueryClient();

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminReportsPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(screen.getByText("Instructor Reports")).toBeInTheDocument();
  });

  test("an admin gets the reports on every game, and can purge them", async () => {
    setupAdminUser();
    axiosMock
      .onGet("/api/reports")
      .reply(200, [reportFixtures.threeReports[0]]);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter>
          <AdminReportsPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(
      await screen.findByTestId(
        "ReportTable-cell-row-0-col-Purge Older Reports-button",
      ),
    ).toBeInTheDocument();
    expect(axiosMock.history.get.map((request) => request.url)).not.toContain(
      "/api/reports/managed",
    );
  });

  test("an instructor gets the reports on their own games, and cannot purge them", async () => {
    setupAdminUser();
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.instructorUser);
    axiosMock.onGet("/api/reports").reply(200, []);
    axiosMock
      .onGet("/api/reports/managed")
      .reply(200, [reportFixtures.threeReports[0]]);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter>
          <AdminReportsPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(
      await screen.findByTestId(
        "ReportTable-cell-row-0-col-Delete Report-button",
      ),
    ).toBeInTheDocument();
    expect(screen.queryByText("Purge Older Reports")).not.toBeInTheDocument();
  });

  test("in the instructor view, an admin gets the reports on their own games, and cannot purge them", async () => {
    setupAdminUser();
    axiosMock.onGet("/api/reports").reply(200, reportFixtures.threeReports);
    axiosMock
      .onGet("/api/reports/managed")
      .reply(200, [reportFixtures.threeReports[0]]);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter initialEntries={["/instructor/reports"]}>
          <AdminReportsPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(
      await screen.findByTestId(
        "ReportTable-cell-row-0-col-Delete Report-button",
      ),
    ).toBeInTheDocument();
    expect(
      screen.queryByTestId("ReportTable-cell-row-1-col-Delete Report-button"),
    ).not.toBeInTheDocument();
    expect(screen.queryByText("Purge Older Reports")).not.toBeInTheDocument();
    expect(
      axiosMock.history.get
        .filter((request) => request.url === "/api/reports/managed")
        .map((request) => request.params),
    ).toEqual([{ ownOnly: true }]);
    expect(axiosMock.history.get.map((request) => request.url)).not.toContain(
      "/api/reports",
    );
  });
});
