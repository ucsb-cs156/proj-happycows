import { render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import App from "../App";
import { vi } from "vitest";

vi.mock("main/pages/AdminJobsPage", () => ({ default: () => "jobs" }));
vi.mock("main/pages/AdminJobLogPage", () => ({ default: () => "job-log" }));
vi.mock("main/pages/AdminReportsPage", () => ({ default: () => "reports" }));
vi.mock("main/pages/AdminViewReportPage", () => ({ default: () => "report" }));
vi.mock("main/pages/NotFoundPage", () => ({ default: () => "not-found" }));

describe("Job and report routes", () => {
  const axiosMock = new AxiosMockAdapter(axios);

  const routes = [
    ["/admin/jobs", "jobs"],
    ["/admin/jobs/logs/7", "job-log"],
    ["/admin/reports", "reports"],
    ["/admin/report/7", "report"],
    // the same pages in the instructor view (#500)
    ["/instructor/jobs", "jobs"],
    ["/instructor/jobs/logs/7", "job-log"],
    ["/instructor/reports", "reports"],
    ["/instructor/report/7", "report"],
  ];

  const renderAppAs = (user, path) => {
    axiosMock.reset();
    axiosMock.onGet("/api/currentUser").reply(200, user);
    axiosMock.onPost("/api/currentUser/last-online").reply(200, {});
    window.history.pushState({}, "", path);

    render(
      <QueryClientProvider
        client={
          new QueryClient({ defaultOptions: { queries: { retry: false } } })
        }
      >
        <App />
      </QueryClientProvider>,
    );
  };

  test.each(routes)("an instructor can open %s", async (path, page) => {
    renderAppAs(apiCurrentUserFixtures.instructorUser, path);

    expect(await screen.findByText(page)).toBeInTheDocument();
  });

  test.each(routes)("an admin can open %s", async (path, page) => {
    renderAppAs(apiCurrentUserFixtures.adminUser, path);

    expect(await screen.findByText(page)).toBeInTheDocument();
  });

  test.each(["/admin/jobs", "/instructor/jobs"])(
    "a player cannot open %s",
    async (path) => {
      renderAppAs(apiCurrentUserFixtures.userOnly, path);

      expect(await screen.findByText("not-found")).toBeInTheDocument();
      expect(screen.queryByText("jobs")).not.toBeInTheDocument();
    },
  );
});
