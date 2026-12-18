import React from "react";
import {
  render,
  screen,
  fireEvent,
  waitFor,
  within,
} from "@testing-library/react";
import { MemoryRouter, Routes, Route } from "react-router";
import "@testing-library/jest-dom";
import DashboardPage from "main/pages/DashboardPage";

import { QueryClient, QueryClientProvider } from "react-query";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import { beforeEach, describe, expect, test, vi } from "vitest";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import { toast } from "react-toastify";

const mockNavigate = vi.fn();
vi.mock("react-router", async () => {
  const originalModule = await vi.importActual("react-router");
  return {
    __esModule: true,
    ...originalModule,
    useNavigate: () => mockNavigate,
  };
});

const axiosMock = new AxiosMockAdapter(axios);

const createTestQueryClient = () =>
  new QueryClient({
    defaultOptions: {
      queries: {
        retry: false,
      },
    },
  });

function renderWithRoute(
  initialEntry,
  routePath = "/dashboard/:gameId",
  queryClient = createTestQueryClient(),
) {
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialEntry]}>
        <Routes>
          <Route path={routePath} element={<DashboardPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

const baseGamePlus = {
  game: {
    id: 7,
    name: "Test Game 7",
    hidden: false,
    startingDate: "2025-01-01T00:00:00",
    showLeaderboard: true,
    showOverviewSection: true,
    showCowsPerFarmerSection: true,
    showCapacitySection: true,
    showHistogramSection: true,
    showTrendsSection: true,
    showHealthSection: true,
    showTotalCowsSection: true,
    showCapacityOverTimeSection: true,
  },
  totalUsers: 4,
  totalCows: 11,
  effectiveCapacity: 20,
  averageCowsPerFarmer: 2.75,
  medianCowsPerFarmer: 2.5,
  minimumCowsPerFarmer: 1,
  maximumCowsPerFarmer: 5,
  standardDeviationCowsPerFarmer: 1.479,
  averageCowHealth: 87.654,
};

beforeEach(() => {
  axiosMock.reset();
  axiosMock.resetHistory();
  axiosMock
    .onGet("/api/systemInfo")
    .reply(200, systemInfoFixtures.showingNeither);
  axiosMock.onGet("/api/game/numcows").reply(200, [1, 2, 3, 5, 10, 15]);
  axiosMock.onGet("/api/game/timeseries").reply(200, []);
  axiosMock.onGet("/api/farmer/game/all").reply(200, []);
  axiosMock.onPut("/api/game/dashboardSettings").reply(200, {
    ...baseGamePlus.game,
  });
});

describe("DashboardPage as instructor", () => {
  beforeEach(() => {
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.instructorUser);
    axiosMock.onGet("/api/game/plus").reply(200, baseGamePlus);
  });

  test("shows management controls for an owned game", async () => {
    axiosMock.onGet("/api/game/managedplus").reply(200, [baseGamePlus]);
    const queryClient = createTestQueryClient();
    renderWithRoute("/dashboard/7", "/dashboard/:gameId", queryClient);
    expect(
      await screen.findByTestId("DashboardPage-admin-controls"),
    ).toBeInTheDocument();
    expect(queryClient.getQueryData(["/api/game/managedplus"])).toEqual([
      baseGamePlus,
    ]);
  });

  test("does not show management controls for another game", async () => {
    const otherGame = {
      ...baseGamePlus,
      game: { ...baseGamePlus.game, id: 8 },
    };
    axiosMock.onGet("/api/game/managedplus").reply(200, [otherGame]);
    const queryClient = createTestQueryClient();
    renderWithRoute("/dashboard/7", "/dashboard/:gameId", queryClient);
    await screen.findByRole("heading", { name: /test game 7/i });
    await waitFor(() =>
      expect(queryClient.getQueryData(["/api/game/managedplus"])).toEqual([
        otherGame,
      ]),
    );
    expect(
      screen.queryByTestId("DashboardPage-admin-controls"),
    ).not.toBeInTheDocument();
  });

  test("reports the GET request when managed games cannot be loaded", async () => {
    axiosMock.onGet("/api/game/managedplus").reply(500, {});
    const toastError = vi.spyOn(toast, "error").mockImplementation(() => {});
    try {
      renderWithRoute("/dashboard/7");
      await waitFor(() =>
        expect(toastError).toHaveBeenCalledWith(
          "Error communicating with backend via GET on /api/game/managedplus",
        ),
      );
    } finally {
      toastError.mockRestore();
    }
  });
});

test.each([
  ["ordinary users", apiCurrentUserFixtures.userOnly],
  ["site admins", apiCurrentUserFixtures.adminUser],
  [
    "site admins who are also instructors",
    {
      ...apiCurrentUserFixtures.adminUser,
      roles: [
        ...apiCurrentUserFixtures.adminUser.roles,
        { authority: "ROLE_INSTRUCTOR" },
      ],
    },
  ],
])("does not fetch managed games for %s", async (_label, user) => {
  axiosMock.onGet("/api/currentUser").reply(200, user);
  axiosMock.onGet("/api/game/plus").reply(200, baseGamePlus);
  axiosMock.onGet("/api/game/managedplus").reply(200, [baseGamePlus]);
  const queryClient = createTestQueryClient();
  renderWithRoute("/dashboard/7", "/dashboard/:gameId", queryClient);
  await screen.findByRole("heading", { name: /test game 7/i });
  await waitFor(() =>
    expect(queryClient.getQueryData("/api/currentUser")?.root?.roles).toEqual(
      user.roles,
    ),
  );
  expect(
    axiosMock.history.get.filter((r) => r.url === "/api/game/managedplus"),
  ).toHaveLength(0);
});

describe("DashboardPage as admin", () => {
  beforeEach(() => {
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.adminUser);
    axiosMock.onGet("/api/game/plus").reply(200, baseGamePlus);
  });

  test("renders dashboard with overview, admin controls, and all sections", async () => {
    renderWithRoute("/dashboard/7");

    const mainHeading = await screen.findByRole("heading", {
      name: /test game 7/i,
    });
    expect(mainHeading).toBeInTheDocument();

    expect(screen.getByTestId("DashboardPage-showDashboard")).toBeChecked();
    expect(screen.getByTestId("DashboardPage-viewAsStudent")).not.toBeChecked();

    expect(
      screen.getByTestId("DashboardPage-OverviewSection"),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId("DashboardPage-CowsPerFarmerSection"),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId("DashboardPage-CapacitySection"),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId("DashboardPage-HistogramSection"),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId("DashboardPage-TrendsSection"),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId("DashboardPage-HealthSection"),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId("DashboardPage-TotalCowsSection"),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId("DashboardPage-CapacityOverTimeSection"),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId("DashboardPage-LeaderboardSection"),
    ).toBeInTheDocument();

    const totalFarmersCard = (
      await screen.findByText(/total farmers/i)
    ).closest(".card");
    expect(within(totalFarmersCard).getByText("4")).toBeInTheDocument();

    const overviewSection = screen.getByTestId("DashboardPage-OverviewSection");
    const totalCowsCard = within(overviewSection)
      .getByText("Total Cows", { selector: ".card-title" })
      .closest(".card");
    expect(within(totalCowsCard).getByText("11")).toBeInTheDocument();

    const averageCard = screen.getByText("Average").closest(".card");
    expect(within(averageCard).getByText("2.8")).toBeInTheDocument();

    const medianCard = screen.getByText("Median").closest(".card");
    expect(within(medianCard).getByText("2.5")).toBeInTheDocument();

    const minCard = screen.getByText("Min").closest(".card");
    expect(within(minCard).getByText("1.0")).toBeInTheDocument();

    const maxCard = screen.getByText("Max").closest(".card");
    expect(within(maxCard).getByText("5.0")).toBeInTheDocument();

    const stdDevCard = screen.getByText("StdDev").closest(".card");
    expect(within(stdDevCard).getByText("1.5")).toBeInTheDocument();

    const capacitySection = screen.getByTestId("DashboardPage-CapacitySection");
    const capacityTotalCowsCard = within(capacitySection)
      .getByText("Total Cows", { selector: ".card-title" })
      .closest(".card");
    expect(within(capacityTotalCowsCard).getByText("11")).toBeInTheDocument();

    const effCapCard = screen.getByText("Effective Capacity").closest(".card");
    expect(within(effCapCard).getByText("20")).toBeInTheDocument();

    const percentageCard = screen
      .getByText("% Effective Capacity")
      .closest(".card");
    expect(within(percentageCard).getByText("55.00%")).toBeInTheDocument();

    const avgCowHealthCard = screen
      .getByText("Avg Cow Health")
      .closest(".card");
    expect(within(avgCowHealthCard).getByText("87.7")).toBeInTheDocument();

    const avgCowsPerFarmerCard = screen
      .getByText("Avg Cows/Farmer")
      .closest(".card");
    expect(within(avgCowsPerFarmerCard).getByText("2.8")).toBeInTheDocument();
  });

  test("the leaderboard can't be shown to students, and says so", async () => {
    renderWithRoute("/dashboard/7");

    const section = await screen.findByTestId(
      "DashboardPage-LeaderboardSection",
    );
    expect(
      within(section).getByTestId(
        "DashboardPage-LeaderboardSection-admins-only",
      ),
    ).toHaveTextContent("Only admins can see this");
    expect(within(section).queryByRole("switch")).not.toBeInTheDocument();
    expect(within(section).queryByRole("checkbox")).not.toBeInTheDocument();

    // the other sections have the switch, and no note
    expect(
      screen.getByTestId("DashboardPage-OverviewSection-visible-switch"),
    ).toBeInTheDocument();
    expect(
      screen.queryByTestId("DashboardPage-OverviewSection-admins-only"),
    ).not.toBeInTheDocument();
  });

  test("hides the leaderboard's Activity column when the game is not linked to a course", async () => {
    // baseGamePlus.game has no courseId
    renderWithRoute("/dashboard/7");

    await screen.findByRole("heading", { name: /test game 7/i });

    expect(
      screen.queryByTestId("LeaderboardTable-header-Activity"),
    ).not.toBeInTheDocument();
  });

  test("shows the leaderboard's Activity column when the game is linked to a course", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, {
      ...baseGamePlus,
      game: { ...baseGamePlus.game, courseId: 5 },
    });
    axiosMock.onGet("/api/farmer/game/all").reply(200, [
      {
        userId: 1,
        gameId: 7,
        username: "student1",
        totalWealth: 100,
        numOfCows: 1,
        cowHealth: 100,
        cowsBought: 1,
        cowsSold: 0,
        cowDeaths: 0,
        student: true,
      },
    ]);

    renderWithRoute("/dashboard/7");

    expect(
      await screen.findByTestId("LeaderboardTable-header-Activity"),
    ).toBeInTheDocument();
  });

  test("shows a loading message before the game data has loaded", async () => {
    let resolvePlus;
    const plusPromise = new Promise((resolve) => {
      resolvePlus = resolve;
    });
    axiosMock
      .onGet("/api/game/plus")
      .reply(() => plusPromise.then(() => [200, baseGamePlus]));

    renderWithRoute("/dashboard/7");

    expect(await screen.findByText(/loading/i)).toBeInTheDocument();

    resolvePlus();

    await screen.findByRole("heading", { name: /test game 7/i });
    expect(screen.queryByText(/loading\.\.\./i)).not.toBeInTheDocument();
  });

  test("shows the eye-slash icon when the game is hidden", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, {
      ...baseGamePlus,
      game: {
        ...baseGamePlus.game,
        hidden: true,
      },
    });

    renderWithRoute("/dashboard/7");

    const mainHeading = await screen.findByRole("heading", {
      name: /test game 7/i,
    });
    expect(mainHeading.querySelector(".fa-eye-slash")).toBeInTheDocument();
  });

  test("does not show the eye-slash icon when the game is not hidden", async () => {
    renderWithRoute("/dashboard/7");

    const mainHeading = await screen.findByRole("heading", {
      name: /test game 7/i,
    });
    expect(mainHeading.querySelector(".fa-eye-slash")).not.toBeInTheDocument();
  });

  test("clicking the Back button navigates back", async () => {
    renderWithRoute("/dashboard/7");

    const backButton = await screen.findByTestId("DashboardPage-back-button");
    fireEvent.click(backButton);

    expect(mockNavigate).toHaveBeenCalledWith(-1);
  });

  test("toggling 'Show Dashboard to Students' calls the dashboardSettings endpoint and updates the switch", async () => {
    // Use a stateful mock so that, like the real backend, the GET response
    // reflects the values most recently saved via PUT. This ensures the
    // toggle isn't just sent to the backend, but also actually reflected
    // back in the UI after the query cache is invalidated and refetched.
    let game = { ...baseGamePlus.game };
    axiosMock
      .onGet("/api/game/plus")
      .reply(() => [200, { ...baseGamePlus, game }]);
    axiosMock.onPut("/api/game/dashboardSettings").reply((config) => {
      const body = JSON.parse(config.data);
      game = { ...game, ...body };
      return [200, game];
    });

    renderWithRoute("/dashboard/7");

    const masterSwitch = await screen.findByTestId(
      "DashboardPage-showDashboard",
    );
    expect(masterSwitch).toBeChecked();
    fireEvent.click(masterSwitch);

    await waitFor(() => {
      expect(
        axiosMock.history.put.filter(
          (call) => call.url === "/api/game/dashboardSettings",
        ),
      ).toHaveLength(1);
    });
    const body = JSON.parse(axiosMock.history.put[0].data);
    expect(body.showLeaderboard).toBe(false);

    await waitFor(() => {
      expect(
        screen.getByTestId("DashboardPage-showDashboard"),
      ).not.toBeChecked();
    });
  });

  test("toggling a section's visibility switch calls the dashboardSettings endpoint and updates the switch", async () => {
    // Stateful mock, see comment in the test above for rationale.
    let game = { ...baseGamePlus.game };
    axiosMock
      .onGet("/api/game/plus")
      .reply(() => [200, { ...baseGamePlus, game }]);
    axiosMock.onPut("/api/game/dashboardSettings").reply((config) => {
      const body = JSON.parse(config.data);
      game = { ...game, ...body };
      return [200, game];
    });

    renderWithRoute("/dashboard/7");

    const overviewSwitch = await screen.findByTestId(
      "DashboardPage-OverviewSection-visible-switch",
    );
    expect(overviewSwitch).toHaveAttribute(
      "id",
      "DashboardPage-OverviewSection-visible-switch",
    );
    expect(overviewSwitch).toBeChecked();
    const overviewCard = screen.getByTestId("DashboardPage-OverviewSection");
    expect(
      within(overviewCard).getByText("Shown to Students"),
    ).toBeInTheDocument();

    fireEvent.click(overviewSwitch);

    await waitFor(() => {
      expect(
        axiosMock.history.put.filter(
          (call) => call.url === "/api/game/dashboardSettings",
        ),
      ).toHaveLength(1);
    });
    const body = JSON.parse(axiosMock.history.put[0].data);
    expect(body.showOverviewSection).toBe(false);

    await waitFor(() => {
      expect(
        screen.getByTestId("DashboardPage-OverviewSection-visible-switch"),
      ).not.toBeChecked();
    });
    expect(
      within(overviewCard).getByText("Hidden from Students"),
    ).toBeInTheDocument();
  });

  test("shows 'Hidden from Students' label for a section marked not visible", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, {
      ...baseGamePlus,
      game: {
        ...baseGamePlus.game,
        showOverviewSection: false,
      },
    });

    renderWithRoute("/dashboard/7");

    const overviewSwitch = await screen.findByTestId(
      "DashboardPage-OverviewSection-visible-switch",
    );
    expect(overviewSwitch).not.toBeChecked();
    expect(
      screen.getByText("Hidden from Students", { selector: "label" }),
    ).toBeInTheDocument();
  });

  test.each([
    ["CowsPerFarmerSection", "showCowsPerFarmerSection"],
    ["CapacitySection", "showCapacitySection"],
    ["HistogramSection", "showHistogramSection"],
    ["TrendsSection", "showTrendsSection"],
    ["HealthSection", "showHealthSection"],
    ["TotalCowsSection", "showTotalCowsSection"],
    ["CapacityOverTimeSection", "showCapacityOverTimeSection"],
  ])(
    "toggling the %s visibility switch calls the dashboardSettings endpoint and updates the switch",
    async (sectionName, fieldName) => {
      // Stateful mock, see comment in the "Overview" toggle test above.
      let game = { ...baseGamePlus.game };
      axiosMock
        .onGet("/api/game/plus")
        .reply(() => [200, { ...baseGamePlus, game }]);
      axiosMock.onPut("/api/game/dashboardSettings").reply((config) => {
        const body = JSON.parse(config.data);
        game = { ...game, ...body };
        return [200, game];
      });

      renderWithRoute("/dashboard/7");

      const sectionSwitch = await screen.findByTestId(
        `DashboardPage-${sectionName}-visible-switch`,
      );
      expect(sectionSwitch).toBeChecked();
      fireEvent.click(sectionSwitch);

      await waitFor(() => {
        expect(
          axiosMock.history.put.filter(
            (call) => call.url === "/api/game/dashboardSettings",
          ),
        ).toHaveLength(1);
      });
      const body = JSON.parse(axiosMock.history.put[0].data);
      expect(body[fieldName]).toBe(false);

      await waitFor(() => {
        expect(
          screen.getByTestId(`DashboardPage-${sectionName}-visible-switch`),
        ).not.toBeChecked();
      });
    },
  );

  test("'View as Student' hides sections marked not visible and admin controls remain", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, {
      ...baseGamePlus,
      game: {
        ...baseGamePlus.game,
        showHistogramSection: false,
      },
    });

    renderWithRoute("/dashboard/7");

    await screen.findByTestId("DashboardPage-HistogramSection");

    const viewAsStudentSwitch = screen.getByTestId(
      "DashboardPage-viewAsStudent",
    );
    fireEvent.click(viewAsStudentSwitch);

    await waitFor(() => {
      expect(
        screen.queryByTestId("DashboardPage-HistogramSection"),
      ).not.toBeInTheDocument();
    });
    expect(
      screen.queryByTestId("DashboardPage-LeaderboardSection"),
    ).not.toBeInTheDocument();
    // The admin master controls are still shown even in "View as Student" mode
    expect(
      screen.getByTestId("DashboardPage-showDashboard"),
    ).toBeInTheDocument();
    expect(
      screen.queryByTestId("DashboardPage-OverviewSection-visible-switch"),
    ).not.toBeInTheDocument();
  });

  test("shows 'not authorized' message when viewing as student and dashboard hidden", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, {
      ...baseGamePlus,
      game: {
        ...baseGamePlus.game,
        showLeaderboard: false,
      },
    });

    renderWithRoute("/dashboard/7");

    await screen.findByTestId("DashboardPage-showDashboard");
    fireEvent.click(screen.getByTestId("DashboardPage-viewAsStudent"));

    expect(
      await screen.findByText(/you're not authorized to see the dashboard/i),
    ).toBeInTheDocument();
  });

  test("renders safely when id is missing", async () => {
    renderWithRoute("/dashboard", "/dashboard");

    await waitFor(() => {
      expect(
        axiosMock.history.get.filter((call) => call.url === "/api/game/plus"),
      ).toHaveLength(0);
    });
  });
});

describe("DashboardPage as student", () => {
  beforeEach(() => {
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.userOnly);
  });

  test("renders dashboard sections marked visible when showLeaderboard is true", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, baseGamePlus);

    renderWithRoute("/dashboard/7");

    expect(
      await screen.findByTestId("DashboardPage-OverviewSection"),
    ).toBeInTheDocument();
    expect(
      screen.queryByTestId("DashboardPage-showDashboard"),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId("DashboardPage-OverviewSection-visible-switch"),
    ).not.toBeInTheDocument();
  });

  test("hides sections that the instructor has marked not visible", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, {
      ...baseGamePlus,
      game: {
        ...baseGamePlus.game,
        showTrendsSection: false,
      },
    });

    renderWithRoute("/dashboard/7");

    await screen.findByTestId("DashboardPage-OverviewSection");
    expect(
      screen.queryByTestId("DashboardPage-TrendsSection"),
    ).not.toBeInTheDocument();
  });

  test("hides the health section when the instructor has marked it not visible", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, {
      ...baseGamePlus,
      game: {
        ...baseGamePlus.game,
        showHealthSection: false,
      },
    });

    renderWithRoute("/dashboard/7");

    await screen.findByTestId("DashboardPage-OverviewSection");
    expect(
      screen.queryByTestId("DashboardPage-HealthSection"),
    ).not.toBeInTheDocument();
  });

  test("hides the trends and health sections but still shows the total cows section", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, {
      ...baseGamePlus,
      game: {
        ...baseGamePlus.game,
        showTrendsSection: false,
        showHealthSection: false,
      },
    });

    renderWithRoute("/dashboard/7");

    await screen.findByTestId("DashboardPage-OverviewSection");
    expect(
      screen.queryByTestId("DashboardPage-TrendsSection"),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId("DashboardPage-HealthSection"),
    ).not.toBeInTheDocument();
    expect(
      await screen.findByTestId("DashboardPage-TotalCowsSection"),
    ).toBeInTheDocument();
  });

  test("hides the total cows section when the instructor has marked it not visible", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, {
      ...baseGamePlus,
      game: {
        ...baseGamePlus.game,
        showTotalCowsSection: false,
      },
    });

    renderWithRoute("/dashboard/7");

    await screen.findByTestId("DashboardPage-OverviewSection");
    expect(
      screen.queryByTestId("DashboardPage-TotalCowsSection"),
    ).not.toBeInTheDocument();
  });

  test("hides the capacity over time section when the instructor has marked it not visible", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, {
      ...baseGamePlus,
      game: {
        ...baseGamePlus.game,
        showCapacityOverTimeSection: false,
      },
    });

    renderWithRoute("/dashboard/7");

    await screen.findByTestId("DashboardPage-OverviewSection");
    expect(
      screen.queryByTestId("DashboardPage-CapacityOverTimeSection"),
    ).not.toBeInTheDocument();
  });

  test("the capacity over time section offers selectors for Effective Capacity, Total Cows, and Health", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, baseGamePlus);
    axiosMock.onGet("/api/game/timeseries").reply(200, [
      {
        name: "Health",
        color: "#0088FE",
        percentage: true,
        values: [{ date: "2025-01-01T00:00:00Z", value: 90 }],
      },
      {
        name: "Total Cows",
        color: "#FF8042",
        values: [{ date: "2025-01-01T00:00:00Z", value: 10 }],
      },
      {
        name: "Effective Capacity",
        color: "#00C49F",
        values: [{ date: "2025-01-01T00:00:00Z", value: 20 }],
      },
    ]);

    renderWithRoute("/dashboard/7");

    const selectors = await screen.findByTestId(
      "DashboardPage-CapacityOverTimeSection-time-series-selectors",
    );
    expect(
      within(selectors).getByTestId(
        "DashboardPage-CapacityOverTimeSection-time-series-selector-effective-capacity-wrapper",
      ),
    ).toBeInTheDocument();
    expect(
      within(selectors).getByTestId(
        "DashboardPage-CapacityOverTimeSection-time-series-selector-total-cows-wrapper",
      ),
    ).toBeInTheDocument();
    expect(
      within(selectors).getByTestId(
        "DashboardPage-CapacityOverTimeSection-time-series-selector-health-wrapper",
      ),
    ).toBeInTheDocument();
  });

  test("the trends over time section only offers selectors for Health and Total Cows, not Effective Capacity", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, baseGamePlus);
    axiosMock.onGet("/api/game/timeseries").reply(200, [
      {
        name: "Health",
        color: "#0088FE",
        percentage: true,
        values: [{ date: "2025-01-01T00:00:00Z", value: 90 }],
      },
      {
        name: "Total Cows",
        color: "#FF8042",
        values: [{ date: "2025-01-01T00:00:00Z", value: 10 }],
      },
      {
        name: "Effective Capacity",
        color: "#00C49F",
        values: [{ date: "2025-01-01T00:00:00Z", value: 20 }],
      },
    ]);

    renderWithRoute("/dashboard/7");

    const selectors = await screen.findByTestId(
      "DashboardPage-TrendsSection-time-series-selectors",
    );
    expect(
      within(selectors).getByTestId(
        "DashboardPage-TrendsSection-time-series-selector-health-wrapper",
      ),
    ).toBeInTheDocument();
    expect(
      within(selectors).getByTestId(
        "DashboardPage-TrendsSection-time-series-selector-total-cows-wrapper",
      ),
    ).toBeInTheDocument();
    expect(
      within(selectors).queryByTestId(
        "DashboardPage-TrendsSection-time-series-selector-effective-capacity-wrapper",
      ),
    ).not.toBeInTheDocument();
  });

  test("the health over time section shows only Health, with no selector checkboxes", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, baseGamePlus);
    axiosMock.onGet("/api/game/timeseries").reply(200, [
      {
        name: "Health",
        color: "#0088FE",
        percentage: true,
        values: [{ date: "2025-01-01T00:00:00Z", value: 90 }],
      },
      {
        name: "Total Cows",
        color: "#FF8042",
        values: [{ date: "2025-01-01T00:00:00Z", value: 10 }],
      },
    ]);

    renderWithRoute("/dashboard/7");

    await screen.findByTestId("DashboardPage-HealthSection-time-series");
    expect(
      screen.queryByTestId("DashboardPage-HealthSection-time-series-selectors"),
    ).not.toBeInTheDocument();
    expect(
      within(
        screen.getByTestId("DashboardPage-HealthSection-time-series"),
      ).queryByText("Total Cows"),
    ).not.toBeInTheDocument();
  });

  test("the total cows over time section shows only Total Cows, with no selector checkboxes", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, baseGamePlus);
    axiosMock.onGet("/api/game/timeseries").reply(200, [
      {
        name: "Health",
        color: "#0088FE",
        percentage: true,
        values: [{ date: "2025-01-01T00:00:00Z", value: 90 }],
      },
      {
        name: "Total Cows",
        color: "#FF8042",
        values: [{ date: "2025-01-01T00:00:00Z", value: 10 }],
      },
    ]);

    renderWithRoute("/dashboard/7");

    await screen.findByTestId("DashboardPage-TotalCowsSection-time-series");
    expect(
      screen.queryByTestId(
        "DashboardPage-TotalCowsSection-time-series-selectors",
      ),
    ).not.toBeInTheDocument();
    expect(
      within(
        screen.getByTestId("DashboardPage-TotalCowsSection-time-series"),
      ).queryByText("Health"),
    ).not.toBeInTheDocument();
  });

  test("hides the overview section when the instructor has marked it not visible", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, {
      ...baseGamePlus,
      game: {
        ...baseGamePlus.game,
        showOverviewSection: false,
      },
    });

    renderWithRoute("/dashboard/7");

    await screen.findByTestId("DashboardPage-CowsPerFarmerSection");
    expect(
      screen.queryByTestId("DashboardPage-OverviewSection"),
    ).not.toBeInTheDocument();
  });

  test("hides the cows-per-farmer section when the instructor has marked it not visible", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, {
      ...baseGamePlus,
      game: {
        ...baseGamePlus.game,
        showCowsPerFarmerSection: false,
      },
    });

    renderWithRoute("/dashboard/7");

    await screen.findByTestId("DashboardPage-OverviewSection");
    expect(
      screen.queryByTestId("DashboardPage-CowsPerFarmerSection"),
    ).not.toBeInTheDocument();
  });

  test("hides the capacity section when the instructor has marked it not visible", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, {
      ...baseGamePlus,
      game: {
        ...baseGamePlus.game,
        showCapacitySection: false,
      },
    });

    renderWithRoute("/dashboard/7");

    await screen.findByTestId("DashboardPage-OverviewSection");
    expect(
      screen.queryByTestId("DashboardPage-CapacitySection"),
    ).not.toBeInTheDocument();
  });

  test("never shows the leaderboard, or asks for everyone's numbers", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, {
      ...baseGamePlus,
      // an old setting that used to show the leaderboard to students
      game: { ...baseGamePlus.game, showFarmerLeaderboardSection: true },
    });

    renderWithRoute("/dashboard/7");

    await screen.findByTestId("DashboardPage-OverviewSection");
    await waitFor(() => {
      expect(
        axiosMock.history.get.filter((c) => c.url === "/api/game/numcows"),
      ).not.toHaveLength(0);
    });
    expect(
      screen.queryByTestId("DashboardPage-LeaderboardSection"),
    ).not.toBeInTheDocument();
    expect(
      axiosMock.history.get.filter((c) => c.url === "/api/farmer/game/all"),
    ).toHaveLength(0);
  });

  test("shows 'not authorized' message when showLeaderboard is false", async () => {
    axiosMock.onGet("/api/game/plus").reply(200, {
      ...baseGamePlus,
      game: {
        ...baseGamePlus.game,
        showLeaderboard: false,
      },
    });

    renderWithRoute("/dashboard/7");

    expect(
      await screen.findByText(/you're not authorized to see the dashboard/i),
    ).toBeInTheDocument();
    expect(
      screen.queryByTestId("DashboardPage-OverviewSection"),
    ).not.toBeInTheDocument();
  });
});
