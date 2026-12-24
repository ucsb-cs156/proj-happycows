import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter } from "react-router";
import LeaderboardTable from "main/components/Leaderboard/LeaderboardTable";
import { currentUserFixtures } from "fixtures/currentUserFixtures";
import leaderboardFixtures from "fixtures/leaderboardFixtures";
import { vi } from "vitest";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";

const mockedNavigate = vi.fn();

vi.mock("react-router", async () => ({
  ...(await vi.importActual("react-router")),
  useNavigate: () => mockedNavigate,
}));

describe("LeaderboardTable tests", () => {
  const queryClient = new QueryClient();

  beforeEach(() => {
    localStorage.clear();
  });

  test("a manager can confirm removing a farmer", async () => {
    const axiosMock = new AxiosMockAdapter(axios);
    axiosMock.onDelete("/api/game/1/users/1").reply(200, {});
    const confirm = vi
      .spyOn(window, "confirm")
      .mockReturnValueOnce(false)
      .mockReturnValueOnce(true);
    const client = new QueryClient();
    const invalidateQueries = vi.spyOn(client, "invalidateQueries");
    render(
      <QueryClientProvider client={client}>
        <MemoryRouter>
          <LeaderboardTable
            leaderboardUsers={leaderboardFixtures.oneFarmerLB}
            isAdminView
            gameId="1"
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );
    fireEvent.click(screen.getByRole("button", { name: "Remove" }));
    expect(axiosMock.history.delete).toHaveLength(0);
    fireEvent.click(screen.getByRole("button", { name: "Remove" }));
    await waitFor(() =>
      expect(invalidateQueries).toHaveBeenCalledWith(["/api/game/plus?id=1"]),
    );
    expect(axiosMock.history.delete).toHaveLength(1);
    expect(axiosMock.history.delete[0].url).toBe("/api/game/1/users/1");
    expect(invalidateQueries).toHaveBeenCalledTimes(2);
    expect(invalidateQueries).toHaveBeenCalledWith([
      "/api/farmer/game/all?gameId=1",
    ]);
    expect(confirm).toHaveBeenCalledWith("Remove one from this game?");
    confirm.mockRestore();
    axiosMock.restore();
  });

  test("renders without crashing for empty table with user not logged in", () => {
    const currentUser = null;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <LeaderboardTable leaderboardUsers={[]} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );
  });
  test("renders without crashing for empty table for ordinary user", () => {
    const currentUser = currentUserFixtures.userOnly;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <LeaderboardTable leaderboardUsers={[]} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );
  });

  test("renders without crashing for empty table for admin", () => {
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <LeaderboardTable leaderboardUsers={[]} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );
  });

  test("Has the expected column headers and content for adminUser", () => {
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <LeaderboardTable
            leaderboardUsers={leaderboardFixtures.fiveFarmerLB}
            currentUser={currentUser}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const expectedHeaders = [
      "Farmer",
      "Total Wealth",
      "Cows Owned",
      "Cow Health",
      "Cows Bought",
      "Cows Sold",
      "Cow Deaths",
    ];
    const expectedFields = [
      "Farmer",
      "totalWealth",
      "numOfCows",
      "cowHealth",
      "cowsBought",
      "cowsSold",
      "cowDeaths",
    ];
    const testId = "LeaderboardTable";

    expectedHeaders.forEach((headerText) => {
      const header = screen.getByText(headerText);
      expect(header).toBeInTheDocument();
    });

    expectedFields.forEach((field) => {
      const header = screen.getByTestId(`${testId}-cell-row-0-col-${field}`);
      expect(header).toBeInTheDocument();
    });

    expect(
      screen.getByTestId(`${testId}-cell-row-0-col-Farmer`),
    ).toHaveTextContent("one");
    expect(
      screen.getByTestId(`${testId}-cell-row-0-col-totalWealth`),
    ).toHaveTextContent("$1,000.00");
    expect(
      screen.getByTestId(`${testId}-cell-row-0-col-numOfCows`),
    ).toHaveTextContent("12");
    expect(
      screen.getByTestId(`${testId}-cell-row-0-col-cowHealth`),
    ).toHaveTextContent("93.50");
    expect(
      screen.getByTestId(`${testId}-cell-row-0-col-cowsBought`),
    ).toHaveTextContent("11");
    expect(
      screen.getByTestId(`${testId}-cell-row-0-col-cowsSold`),
    ).toHaveTextContent("10");
    expect(
      screen.getByTestId(`${testId}-cell-row-0-col-cowDeaths`),
    ).toHaveTextContent("9");
  });

  test("Total wealth is formatted correctly", () => {
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <LeaderboardTable
            leaderboardUsers={leaderboardFixtures.fiveFarmerLB}
            currentUser={currentUser}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(screen.getAllByText("$1,000.00")[0]).toHaveStyle(
      "text-align: right;",
    );
    expect(screen.getAllByText("12")[0]).toHaveStyle("text-align: right;");

    expect(screen.getAllByText("93.50")[0]).toHaveStyle("text-align: right;");

    expect(screen.getAllByText("11")[0]).toHaveStyle("text-align: right;");
    expect(screen.getAllByText("10")[0]).toHaveStyle("text-align: right;");
    expect(screen.getAllByText("9")[0]).toHaveStyle("text-align: right;");
  });

  test("Users are sorted correctly by total wealth", () => {
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <LeaderboardTable
            leaderboardUsers={leaderboardFixtures.threeFarmerLB}
            currentUser={currentUser}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );
    // expected orders for sorting ascending/descending
    const usersAscending = ["two", "one", "three"];
    const usersDescending = ["three", "one", "two"];

    const wealthHeader = screen.getByTestId(
      "LeaderboardTable-header-totalWealth",
    );
    expect(wealthHeader).toBeInTheDocument();

    fireEvent.click(wealthHeader);
    expect(wealthHeader).toHaveTextContent("Total Wealth 🔼");

    for (let i = 1; i < 3; i++) {
      const username1 = screen.getByText(usersAscending[i - 1]);
      const username2 = screen.getByText(usersAscending[i]);
      expect(username1.compareDocumentPosition(username2)).toBe(4); // username2 follows username 1
    }

    fireEvent.click(wealthHeader);
    expect(wealthHeader).toHaveTextContent("Total Wealth 🔽");

    for (let i = 1; i < 3; i++) {
      const username1 = screen.getByText(usersDescending[i - 1]);
      const username2 = screen.getByText(usersDescending[i]);
      expect(username1.compareDocumentPosition(username2)).toBe(4); // username2 follows username 1
    }
  });

  test("Clicking on link navigates to the correct URL", () => {
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <LeaderboardTable
            leaderboardUsers={leaderboardFixtures.fiveFarmerLB}
            currentUser={currentUser}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const expectedHeaders = [
      "Farmer",
      "Total Wealth",
      "Cows Owned",
      "Cow Health",
      "Cows Bought",
      "Cows Sold",
      "Cow Deaths",
    ];
    const expectedFields = [
      "Farmer",
      "totalWealth",
      "numOfCows",
      "cowHealth",
      "cowsBought",
      "cowsSold",
      "cowDeaths",
    ];
    const testId = "LeaderboardTable";

    expectedHeaders.forEach((headerText) => {
      const header = screen.getByText(headerText);
      expect(header).toBeInTheDocument();
    });

    expectedFields.forEach((field) => {
      const header = screen.getByTestId(`${testId}-cell-row-0-col-${field}`);
      expect(header).toBeInTheDocument();
    });

    const link = screen.getByText("one"); // Update to match the text in your link
    expect(screen.getByText("one")).toHaveAttribute(
      "href",
      "/admin/play/1/user/1",
    );

    fireEvent.click(link);
  });

  test("Activity column is hidden when isAdminView is false", () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <LeaderboardTable
            leaderboardUsers={leaderboardFixtures.fiveFarmerLB}
            isAdminView={false}
            isCourseLinkedGame={true}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(screen.queryByText("Activity")).not.toBeInTheDocument();
  });

  test("Activity column is hidden when isCourseLinkedGame is false, even for an admin", () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <LeaderboardTable
            leaderboardUsers={leaderboardFixtures.fiveFarmerLB}
            isAdminView={true}
            isCourseLinkedGame={false}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(screen.queryByText("Activity")).not.toBeInTheDocument();
  });

  test("Activity column shows a button linking to the correct URL for a student farmer", () => {
    const leaderboardUsers = [
      { ...leaderboardFixtures.fiveFarmerLB[0], student: true },
    ];

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <LeaderboardTable
            leaderboardUsers={leaderboardUsers}
            isAdminView={true}
            isCourseLinkedGame={true}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(
      screen.getByTestId("LeaderboardTable-header-Activity"),
    ).toHaveTextContent("Activity");

    const activityLink = screen.getByTestId(
      "LeaderboardTable-cell-row-0-col-Activity-button",
    );
    expect(activityLink).toHaveAttribute(
      "href",
      "/admin/farmeractivity/1/user/1",
    );
  });

  test("in the instructor view, the links stay in that view (#500)", () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={["/instructor/dashboard/1"]}>
          <LeaderboardTable
            leaderboardUsers={[
              { ...leaderboardFixtures.fiveFarmerLB[0], student: true },
            ]}
            isAdminView={true}
            isCourseLinkedGame={true}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(screen.getByText("one")).toHaveAttribute(
      "href",
      "/instructor/play/1/user/1",
    );
    expect(
      screen.getByTestId("LeaderboardTable-cell-row-0-col-Activity-button"),
    ).toHaveAttribute("href", "/instructor/farmeractivity/1/user/1");
  });

  test('Activity column shows "Not a student" for a non-student farmer', () => {
    const leaderboardUsers = [
      { ...leaderboardFixtures.fiveFarmerLB[0], student: false },
    ];

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <LeaderboardTable
            leaderboardUsers={leaderboardUsers}
            isAdminView={true}
            isCourseLinkedGame={true}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(
      screen.getByTestId(
        "LeaderboardTable-cell-row-0-col-Activity-not-a-student",
      ),
    ).toHaveTextContent("Not a student");
    expect(
      screen.queryByTestId("LeaderboardTable-cell-row-0-col-Activity-button"),
    ).not.toBeInTheDocument();
  });

  test("defaults to a page size of 20 when nothing is stored in localStorage", () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <LeaderboardTable
            leaderboardUsers={leaderboardFixtures.fiveFarmerLB}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const selector = screen.getByTestId("LeaderboardTable-page-size-selector");
    expect(selector).toHaveValue("20");
    expect(localStorage.getItem("leaderboard-page-size")).toBe("20");
  });

  test("selecting a page size stores it in localStorage under 'leaderboard-page-size'", async () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <LeaderboardTable
            leaderboardUsers={leaderboardFixtures.fiveFarmerLB}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const selector = screen.getByTestId("LeaderboardTable-page-size-selector");
    fireEvent.change(selector, { target: { value: "50" } });

    await waitFor(() => {
      expect(localStorage.getItem("leaderboard-page-size")).toBe("50");
    });
  });

  test("uses the page size stored in localStorage when it is a valid option", () => {
    localStorage.setItem("leaderboard-page-size", "100");

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <LeaderboardTable
            leaderboardUsers={leaderboardFixtures.fiveFarmerLB}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const selector = screen.getByTestId("LeaderboardTable-page-size-selector");
    expect(selector).toHaveValue("100");
  });

  test("falls back to 20 and updates localStorage when the stored value is not a valid option", () => {
    localStorage.setItem("leaderboard-page-size", "37");

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <LeaderboardTable
            leaderboardUsers={leaderboardFixtures.fiveFarmerLB}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const selector = screen.getByTestId("LeaderboardTable-page-size-selector");
    expect(selector).toHaveValue("20");
    expect(localStorage.getItem("leaderboard-page-size")).toBe("20");
  });
});
