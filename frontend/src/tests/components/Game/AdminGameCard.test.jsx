import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter } from "react-router";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import AdminGameCard from "main/components/Game/AdminGameCard";
import gamePlusFixtures from "fixtures/gamePlusFixtures";
import { currentUserFixtures } from "fixtures/currentUserFixtures";
import { ownersFixtures } from "fixtures/ownersFixtures";
import * as useBackend from "main/utils/useBackend";
import { onDeleteSuccess } from "main/utils/gameUtils";
import { vi } from "vitest";
import "@testing-library/jest-dom";

const { mockHasRole } = vi.hoisted(() => ({
  mockHasRole: vi.fn(),
}));

// The roles come from mockHasRole, also for the instructor view (#500)
vi.mock("main/utils/currentUser", () => ({
  hasRole: (...args) => mockHasRole(...args),
  canManageCourses: (user) =>
    mockHasRole(user, "ROLE_ADMIN") || mockHasRole(user, "ROLE_INSTRUCTOR"),
  isInstructorOnly: (user) =>
    mockHasRole(user, "ROLE_INSTRUCTOR") && !mockHasRole(user, "ROLE_ADMIN"),
  useCurrentUser: () => ({ data: undefined }),
}));

const mockToast = vi.fn();
vi.mock("react-toastify", async () => {
  const originalModule = await vi.importActual("react-toastify");
  return {
    __esModule: true,
    ...originalModule,
    toast: (x) => mockToast(x),
  };
});

const mockedNavigate = vi.fn();

vi.mock("react-router", async () => ({
  ...(await vi.importActual("react-router")),
  useNavigate: () => mockedNavigate,
}));

describe("AdminGameCard tests", () => {
  const axiosMock = new AxiosMockAdapter(axios);

  beforeEach(() => {
    axiosMock.reset();
    axiosMock.resetHistory();
    axiosMock.onGet("/api/admin/owners").reply(200, ownersFixtures.owners);
    mockedNavigate.mockClear();
    mockToast.mockClear();

    mockHasRole.mockReturnValue(true);
  });

  test("renders without crashing for admin user", () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(screen.getByTestId("AdminGameCard-1")).toBeInTheDocument();
  });

  test("returns null for non-admin user", () => {
    mockHasRole.mockReturnValue(false);

    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.userOnly;

    const { container } = render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(container.firstChild).toBeNull();
  });

  test("shows briefing status, and the edit and delete buttons, to instructors", () => {
    mockHasRole.mockImplementation((_user, role) => role === "ROLE_INSTRUCTOR");
    const commonItem = {
      ...gamePlusFixtures.threeGamePlus[0],
      game: {
        ...gamePlusFixtures.threeGamePlus[0].game,
        consentBriefingId: 7,
      },
    };

    render(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter>
          <AdminGameCard
            commonItem={commonItem}
            currentUser={currentUserFixtures.instructorUser}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(
      screen.getByTestId("AdminGameCard-ConsentBriefing-1"),
    ).toHaveTextContent(/^Active$/);
    expect(screen.getByTestId("AdminGameCard-Edit-1")).toBeInTheDocument();
    expect(screen.getByTestId("AdminGameCard-Delete-1")).toBeInTheDocument();
    // It could tell an instructor who agreed to the research (see issue #447).
    expect(screen.queryByText("Research Data")).not.toBeInTheDocument();
  });

  test("research data button renders with correct href and testid for an admin", () => {
    render(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter>
          <AdminGameCard
            commonItem={gamePlusFixtures.threeGamePlus[0]}
            currentUser={currentUserFixtures.adminUser}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const button = screen.getByText("Research Data");
    expect(button).toHaveAttribute("href", "/admin/researchdata/1");
    expect(screen.getByTestId("AdminGameCard-ResearchData-1")).toBe(button);
  });

  test("shows no briefing status when no briefing is attached", () => {
    const commonItem = gamePlusFixtures.threeGamePlus[0];

    render(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter>
          <AdminGameCard
            commonItem={commonItem}
            currentUser={currentUserFixtures.adminUser}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(
      screen.getByTestId("AdminGameCard-ConsentBriefing-1"),
    ).toHaveTextContent(/^None active$/);
  });

  test("displays all game fields correctly", () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(screen.getByText("com (ID: 1)")).toBeInTheDocument();
    expect(screen.getByText("Cow Price:")).toBeInTheDocument();
    expect(screen.getByText("Milk Price:")).toBeInTheDocument();
    expect(screen.getByText("Start Balance:")).toBeInTheDocument();
    expect(screen.getByText("Starting Date:")).toBeInTheDocument();
    expect(screen.getByText("Last Date:")).toBeInTheDocument();
    expect(screen.getByText("Degrad Rate:")).toBeInTheDocument();
    expect(screen.getByText("Show Dashboard:")).toBeInTheDocument();
    expect(screen.getByText("Show Chat:")).toBeInTheDocument();
    expect(screen.getByText("Total Cows:")).toBeInTheDocument();
    expect(screen.getByText("Cap / User:")).toBeInTheDocument();
    expect(screen.getByText("Carry Cap:")).toBeInTheDocument();
    expect(screen.getByText("Eff Cap:")).toBeInTheDocument();

    const cowPriceLabel = screen.getByText("Cow Price:");
    const cowPriceValue = cowPriceLabel.parentElement.nextElementSibling;
    expect(cowPriceValue).toHaveTextContent("1");
    const milkPriceLabel = screen.getByText("Milk Price:");
    const milkPriceValue = milkPriceLabel.parentElement.nextElementSibling;
    expect(milkPriceValue).toHaveTextContent("1");
    const startBalanceLabel = screen.getByText("Start Balance:");
    const startBalanceValue =
      startBalanceLabel.parentElement.nextElementSibling;
    expect(startBalanceValue).toHaveTextContent("10");
    const startingDateLabel = screen.getByText("Starting Date:");
    const startingDateValue =
      startingDateLabel.parentElement.nextElementSibling;
    expect(startingDateValue).toHaveTextContent("2022-11-22");
    const lastDateLabel = screen.getByText("Last Date:");
    const lastDateValue = lastDateLabel.parentElement.nextElementSibling;
    expect(lastDateValue).toHaveTextContent("2022-11-22");
    const degradationRateLabel = screen.getByText("Degrad Rate:");
    const degradationRateValue =
      degradationRateLabel.parentElement.nextElementSibling;
    expect(degradationRateValue).toHaveTextContent("0.01");
    const showLeaderboardLabel = screen.getByText("Show Dashboard:");
    const showLeaderboardValue =
      showLeaderboardLabel.parentElement.nextElementSibling;
    expect(showLeaderboardValue).toHaveTextContent("false");
    const showChatLabel = screen.getByText("Show Chat:");
    const showChatValue = showChatLabel.parentElement.nextElementSibling;
    expect(showChatValue).toHaveTextContent("false");
    const totalCowsLabel = screen.getByText("Total Cows:");
    const totalCowsValue = totalCowsLabel.parentElement.nextElementSibling;
    expect(totalCowsValue).toHaveTextContent("10");
    const capacityPerUserLabel = screen.getByText("Cap / User:");
    const capacityPerUserValue =
      capacityPerUserLabel.parentElement.nextElementSibling;
    expect(capacityPerUserValue).toHaveTextContent("50");
    const carryingCapacityLabel = screen.getByText("Carry Cap:");
    const carryingCapacityValue =
      carryingCapacityLabel.parentElement.nextElementSibling;
    expect(carryingCapacityValue).toHaveTextContent("100");
    const effectiveCapacityLabel = screen.getByText("Eff Cap:");
    const effectiveCapacityValue =
      effectiveCapacityLabel.parentElement.nextElementSibling;
    expect(effectiveCapacityValue).toHaveTextContent("100");
  });

  test("shows the owner of the game, with a button to change it", async () => {
    render(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter>
          <AdminGameCard
            commonItem={gamePlusFixtures.threeGamePlus[0]}
            currentUser={currentUserFixtures.adminUser}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByTestId("Owner-game-1")).toHaveTextContent(
      "Ines Instructor",
    );
    const label = screen.getByText("Owner:").parentElement;
    expect(label.nextElementSibling).toContainElement(
      screen.getByRole("button", { name: "Change the owner of com" }),
    );
  });

  test.each([
    ["admin", "ROLE_ADMIN", "/api/game/allplus"],
    ["instructor", "ROLE_INSTRUCTOR", "/api/game/managedplus"],
  ])("delete mutation invalidates the %s game cache", (_, role, cacheKey) => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;
    mockHasRole.mockImplementation(
      (_user, requestedRole) => requestedRole === role,
    );

    const useBackendMutationSpy = vi.spyOn(useBackend, "useBackendMutation");

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(useBackendMutationSpy).toHaveBeenCalledWith(
      expect.any(Function),
      { onSuccess: onDeleteSuccess },
      [cacheKey],
    );

    useBackendMutationSpy.mockRestore();
  });

  // See issue #500
  describe("in the instructor view", () => {
    const renderAt = (path) =>
      render(
        <QueryClientProvider client={new QueryClient()}>
          <MemoryRouter initialEntries={[path]}>
            <AdminGameCard
              commonItem={{
                ...gamePlusFixtures.threeGamePlus[1],
                // in a course, so that it has an Activity button
                game: {
                  ...gamePlusFixtures.threeGamePlus[1].game,
                  courseId: 5,
                },
              }}
              currentUser={currentUserFixtures.adminUser}
            />
          </MemoryRouter>
        </QueryClientProvider>,
      );

    test.each([
      ["an admin who is also an instructor", () => true],
      ["an admin", (_user, role) => role === "ROLE_ADMIN"],
    ])(
      "%s gets no admin-only controls, and the links stay in the view",
      (_name, roles) => {
        mockHasRole.mockImplementation(roles);
        const useBackendMutationSpy = vi.spyOn(
          useBackend,
          "useBackendMutation",
        );

        renderAt("/instructor/listgamev2");

        expect(screen.getByTestId("AdminGameCard-2")).toBeInTheDocument();
        expect(screen.queryByText("Owner:")).not.toBeInTheDocument();
        expect(screen.queryByText("Research Data")).not.toBeInTheDocument();
        for (const [testid, path] of [
          ["Announcements", "announcements"],
          ["Chat", "chat"],
          ["Dashboard", "dashboard"],
          ["ConsentBriefings", "game-consent-briefings"],
          ["Activity", "gameactivity"],
        ]) {
          expect(
            screen.getByTestId(`AdminGameCard-${testid}-2`),
          ).toHaveAttribute("href", `/instructor/${path}/2`);
        }
        fireEvent.click(screen.getByTestId("AdminGameCard-Edit-2"));
        expect(mockedNavigate).toHaveBeenCalledWith("/instructor/editgame/2");
        // deleting reloads the list of the instructor view
        expect(useBackendMutationSpy).toHaveBeenCalledWith(
          expect.any(Function),
          { onSuccess: onDeleteSuccess },
          ["/api/game/managedplus"],
        );
        useBackendMutationSpy.mockRestore();
      },
    );

    test("the links stay under /admin elsewhere", () => {
      renderAt("/admin/listgamev2");

      expect(screen.getByTestId("AdminGameCard-Chat-2")).toHaveAttribute(
        "href",
        "/admin/chat/2",
      );
      fireEvent.click(screen.getByTestId("AdminGameCard-Edit-2"));
      expect(mockedNavigate).toHaveBeenCalledWith("/admin/editgame/2");
    });
  });

  test("displays true values for showLeaderboard and showChat", () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[1];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const trueValues = screen.getAllByText("true");
    expect(trueValues.length).toBeGreaterThanOrEqual(2);
  });

  test("displays default values for undefined totalCows and effectiveCapacity", () => {
    const queryClient = new QueryClient();
    const commonItem = {
      ...gamePlusFixtures.threeGamePlus[0],
      totalCows: undefined,
      effectiveCapacity: undefined,
    };
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const zeroValues = screen.getAllByText("0");
    expect(zeroValues.length).toBeGreaterThanOrEqual(2);
  });

  test("formatDate formats date string correctly", () => {
    const queryClient = new QueryClient();
    const commonItem = {
      ...gamePlusFixtures.threeGamePlus[0],
      game: {
        ...gamePlusFixtures.threeGamePlus[0].game,
        startingDate: "2022-11-22T21:23:45",
        lastDate: "2022-12-25T10:30:00",
      },
    };
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(screen.getByText("2022-11-22")).toBeInTheDocument();
    expect(screen.getByText("2022-12-25")).toBeInTheDocument();
  });

  test("modal starts closed", () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(
      screen.queryByTestId("AdminGameCard-Modal-1"),
    ).not.toBeInTheDocument();
  });

  test("delete button opens modal", async () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const deleteButton = screen.getByTestId("AdminGameCard-Delete-1");
    fireEvent.click(deleteButton);

    await waitFor(() => {
      expect(screen.getByTestId("AdminGameCard-Modal-1")).toBeInTheDocument();
    });

    expect(screen.getByText("Confirm Deletion")).toBeInTheDocument();
    expect(
      screen.getByText("Are you sure you want to delete this game?"),
    ).toBeInTheDocument();
  });

  test("modal cancel button closes modal", async () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const deleteButton = screen.getByTestId("AdminGameCard-Delete-1");
    fireEvent.click(deleteButton);

    await waitFor(() => {
      expect(screen.getByTestId("AdminGameCard-Modal-1")).toBeInTheDocument();
    });

    const cancelButton = screen.getByTestId("AdminGameCard-Modal-Cancel-1");
    fireEvent.click(cancelButton);

    await waitFor(() => {
      expect(
        screen.queryByTestId("AdminGameCard-Modal-1"),
      ).not.toBeInTheDocument();
    });
  });

  test("modal delete button confirms deletion", async () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    axiosMock
      .onDelete("/api/game", { params: { id: 1 } })
      .reply(200, "Game with id 1 was deleted");

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const deleteButton = screen.getByTestId("AdminGameCard-Delete-1");
    fireEvent.click(deleteButton);

    await waitFor(() => {
      expect(
        screen.getByTestId("AdminGameCard-Modal-Delete-1"),
      ).toBeInTheDocument();
    });

    const confirmDeleteButton = screen.getByTestId(
      "AdminGameCard-Modal-Delete-1",
    );
    fireEvent.click(confirmDeleteButton);

    await waitFor(() => {
      expect(mockToast).toHaveBeenCalledWith("Game with id 1 was deleted");
    });

    expect(axiosMock.history.delete.length).toBe(1);
    expect(axiosMock.history.delete[0].params).toEqual({ id: 1 });

    await waitFor(() => {
      expect(
        screen.queryByTestId("AdminGameCard-Modal-1"),
      ).not.toBeInTheDocument();
    });
  });

  test("card hover state starts as false", () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const card = screen.getByTestId("AdminGameCard-1");
    expect(card).toHaveStyle({ boxShadow: "0 2px 4px rgba(0,0,0,0.1)" });
  });

  test("card has hover state", () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const card = screen.getByTestId("AdminGameCard-1");

    expect(card).toHaveStyle({ boxShadow: "0 2px 4px rgba(0,0,0,0.1)" });

    fireEvent.mouseEnter(card);
    expect(card).toHaveStyle({ boxShadow: "0 4px 8px rgba(0,0,0,0.17)" });

    fireEvent.mouseLeave(card);
    expect(card).toHaveStyle({ boxShadow: "0 2px 4px rgba(0,0,0,0.1)" });
  });

  test("modal onHide closes modal when escape key is pressed", async () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const deleteButton = screen.getByTestId("AdminGameCard-Delete-1");
    fireEvent.click(deleteButton);

    await waitFor(() => {
      expect(screen.getByTestId("AdminGameCard-Modal-1")).toBeInTheDocument();
    });

    fireEvent.keyDown(document, {
      key: "Escape",
      code: "Escape",
      keyCode: 27,
      charCode: 27,
    });

    await waitFor(() => {
      expect(
        screen.queryByTestId("AdminGameCard-Modal-1"),
      ).not.toBeInTheDocument();
    });
  });

  test("displays all button texts correctly", () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(screen.getByText("Edit")).toBeInTheDocument();
    expect(screen.getByText("Delete")).toBeInTheDocument();
    expect(screen.getByText("Stats CSV")).toBeInTheDocument();
    expect(screen.getByText("Announcements")).toBeInTheDocument();

    expect(screen.getByText("Chat")).toBeInTheDocument();
    expect(screen.getByText("Dashboard")).toBeInTheDocument();
  });

  test("displays all field labels correctly", () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(screen.getByText("Cow Price:")).toBeInTheDocument();
    expect(screen.getByText("Milk Price:")).toBeInTheDocument();
    expect(screen.getByText("Start Balance:")).toBeInTheDocument();
    expect(screen.getByText("Starting Date:")).toBeInTheDocument();
    expect(screen.getByText("Last Date:")).toBeInTheDocument();
    expect(screen.getByText("Degrad Rate:")).toBeInTheDocument();
    expect(screen.getByText("Show Dashboard:")).toBeInTheDocument();
    expect(screen.getByText("Show Chat:")).toBeInTheDocument();
    expect(screen.getByText("Total Cows:")).toBeInTheDocument();
    expect(screen.getByText("Cap / User:")).toBeInTheDocument();
    expect(screen.getByText("Carry Cap:")).toBeInTheDocument();
    expect(screen.getByText("Eff Cap:")).toBeInTheDocument();
  });

  test("works with different game ID", () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[2];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(screen.getByTestId("AdminGameCard-3")).toBeInTheDocument();
    expect(screen.getByText("Not DLG (ID: 3)")).toBeInTheDocument();
  });

  test("formatDate handles different date string formats", () => {
    const queryClient = new QueryClient();
    const commonItem = {
      ...gamePlusFixtures.threeGamePlus[0],
      game: {
        ...gamePlusFixtures.threeGamePlus[0].game,
        startingDate: "2023-01-15T00:00:00.000Z",
        lastDate: "2023-12-31T23:59:59.999Z",
      },
    };
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(screen.getByText("2023-01-15")).toBeInTheDocument();
    expect(screen.getByText("2023-12-31")).toBeInTheDocument();
  });

  test("formatDate handles date string with String conversion", () => {
    const queryClient = new QueryClient();
    const commonItem = {
      ...gamePlusFixtures.threeGamePlus[0],
      game: {
        ...gamePlusFixtures.threeGamePlus[0].game,
        startingDate: 1672531200000,
        lastDate: "2023-01-01",
      },
    };
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const startingDateLabel = screen.getByText("Starting Date:");
    const startingDateElement =
      startingDateLabel.parentElement.nextElementSibling;
    expect(startingDateElement).toBeInTheDocument();
  });

  test("handles zero values correctly", () => {
    const queryClient = new QueryClient();
    const commonItem = {
      ...gamePlusFixtures.threeGamePlus[1],
      effectiveCapacity: 0,
    };
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const zeroValues = screen.getAllByText("0");
    expect(zeroValues.length).toBeGreaterThanOrEqual(2);
  });

  test("modal shows correct button texts", async () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const deleteButton = screen.getByTestId("AdminGameCard-Delete-1");
    fireEvent.click(deleteButton);

    await waitFor(() => {
      expect(screen.getByTestId("AdminGameCard-Modal-1")).toBeInTheDocument();
    });

    expect(screen.getByText("Keep this Game")).toBeInTheDocument();
    expect(screen.getByText("Permanently Delete")).toBeInTheDocument();
  });

  test("edit button navigates to edit page", () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const editButton = screen.getByTestId("AdminGameCard-Edit-1");
    fireEvent.click(editButton);

    expect(mockedNavigate).toHaveBeenCalledWith("/admin/editgame/1");
  });

  test("stats CSV button has correct href", () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const statsCSVButton = screen.getByTestId("AdminGameCard-StatsCSV-1");
    expect(statsCSVButton).toHaveAttribute(
      "href",
      "/api/gamestats/download?gameId=1",
    );
  });

  test("announcements button has correct href", () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const announcementsButton = screen.getByTestId(
      "AdminGameCard-Announcements-1",
    );
    expect(announcementsButton).toHaveAttribute(
      "href",
      "/admin/announcements/1",
    );
  });

  test("handles null totalCows and effectiveCapacity", () => {
    const queryClient = new QueryClient();
    const commonItem = {
      ...gamePlusFixtures.threeGamePlus[0],
      totalCows: null,
      effectiveCapacity: null,
    };
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const totalCowsLabel = screen.getByText("Total Cows:");
    const totalCowsValue = totalCowsLabel.parentElement.nextElementSibling;
    expect(totalCowsValue).toHaveTextContent("0");

    const effectiveCapacityLabel = screen.getByText("Eff Cap:");
    const effectiveCapacityValue =
      effectiveCapacityLabel.parentElement.nextElementSibling;
    expect(effectiveCapacityValue).toHaveTextContent("0");
  });

  test("String conversion works for showLeaderboard and showChat", () => {
    const queryClient = new QueryClient();
    const commonItem = {
      ...gamePlusFixtures.threeGamePlus[0],
      game: {
        ...gamePlusFixtures.threeGamePlus[0].game,
        showLeaderboard: true,
        showChat: false,
      },
    };
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const showLeaderboardLabel = screen.getByText("Show Dashboard:");
    const showLeaderboardValue =
      showLeaderboardLabel.parentElement.nextElementSibling;
    expect(showLeaderboardValue).toHaveTextContent("true");

    const showChatLabel = screen.getByText("Show Chat:");
    const showChatValue = showChatLabel.parentElement.nextElementSibling;
    expect(showChatValue).toHaveTextContent("false");
  });

  test("formatDate uses String conversion and slice", () => {
    const queryClient = new QueryClient();
    const commonItem = {
      ...gamePlusFixtures.threeGamePlus[0],
      game: {
        ...gamePlusFixtures.threeGamePlus[0].game,
        startingDate: "2023-12-25T10:30:00.123Z",
        lastDate: "2024-01-15T23:59:59.999Z",
      },
    };
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(screen.getByText("2023-12-25")).toBeInTheDocument();
    expect(screen.getByText("2024-01-15")).toBeInTheDocument();
  });

  test("modal onHide callback is properly set", async () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const deleteButton = screen.getByTestId("AdminGameCard-Delete-1");
    fireEvent.click(deleteButton);

    await waitFor(() => {
      expect(screen.getByTestId("AdminGameCard-Modal-1")).toBeInTheDocument();
    });

    // The onHide callback should be set and work when cancel is clicked
    // This tests that onHide={() => setShowModal(false)} is properly defined
    const cancelButton = screen.getByTestId("AdminGameCard-Modal-Cancel-1");
    fireEvent.click(cancelButton);

    await waitFor(() => {
      expect(
        screen.queryByTestId("AdminGameCard-Modal-1"),
      ).not.toBeInTheDocument();
    });
  });

  test("confirmDelete sets showModal to false after mutation", async () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    axiosMock
      .onDelete("/api/game", { params: { id: 1 } })
      .reply(200, "Game with id 1 was deleted");

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const deleteButton = screen.getByTestId("AdminGameCard-Delete-1");
    fireEvent.click(deleteButton);

    await waitFor(() => {
      expect(screen.getByTestId("AdminGameCard-Modal-1")).toBeInTheDocument();
    });

    const confirmDeleteButton = screen.getByTestId(
      "AdminGameCard-Modal-Delete-1",
    );
    fireEvent.click(confirmDeleteButton);

    // The modal should close immediately after clicking confirmDelete
    await waitFor(() => {
      expect(
        screen.queryByTestId("AdminGameCard-Modal-1"),
      ).not.toBeInTheDocument();
    });
  });

  test("delete mutation builds correct axios params", () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    let capturedMutationFn;

    vi.spyOn(useBackend, "useBackendMutation").mockImplementation(
      (mutationFn, _config, _deps) => {
        capturedMutationFn ??= mutationFn; // the next one is for the owner
        return {
          mutate: vi.fn(), // minimal stub so component doesn't crash
        };
      },
    );

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const request = capturedMutationFn(commonItem);

    expect(request).toEqual({
      url: "/api/game",
      method: "DELETE",
      params: { id: 1 },
    });
  });

  test("chat button renders with correct href and testid", () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const chatButton = screen.getByText("Chat");
    expect(chatButton).toBeInTheDocument();

    expect(chatButton).toHaveAttribute("href", "/admin/chat/1");

    const testIdElement = screen.getByTestId("AdminGameCard-Chat-1");
    expect(testIdElement).toBe(chatButton);
    expect(chatButton).toHaveTextContent("Chat");
  });

  test("a button opens the page with the consent briefings of the game", () => {
    render(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter>
          <AdminGameCard
            commonItem={gamePlusFixtures.threeGamePlus[0]}
            currentUser={currentUserFixtures.instructorUser}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const button = screen.getByTestId("AdminGameCard-ConsentBriefings-1");
    expect(button).toHaveTextContent("Consent Briefings");
    expect(button).toHaveAttribute("href", "/admin/game-consent-briefings/1");
  });

  test("dashboard button renders with correct href and testid", () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const dashboardButton = screen.getByText("Dashboard");

    expect(dashboardButton).toBeInTheDocument();
    expect(dashboardButton).toHaveAttribute("href", "/admin/dashboard/1");

    const testIdElement = screen.getByTestId("AdminGameCard-Dashboard-1");
    expect(testIdElement).toBe(dashboardButton);

    expect(dashboardButton).toHaveTextContent("Dashboard");
  });

  test("activity button does not render for a game with no courseId", () => {
    const queryClient = new QueryClient();
    const commonItem = gamePlusFixtures.threeGamePlus[0];
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(screen.queryByText("Activity")).not.toBeInTheDocument();
    expect(
      screen.queryByTestId("AdminGameCard-Activity-1"),
    ).not.toBeInTheDocument();
  });

  test("activity button renders with correct href and testid for a game linked to a course", () => {
    const queryClient = new QueryClient();
    const commonItem = {
      ...gamePlusFixtures.threeGamePlus[0],
      game: { ...gamePlusFixtures.threeGamePlus[0].game, courseId: 7 },
    };
    const currentUser = currentUserFixtures.adminUser;

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard commonItem={commonItem} currentUser={currentUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const activityButton = screen.getByText("Activity");

    expect(activityButton).toBeInTheDocument();
    expect(activityButton).toHaveAttribute("href", "/admin/gameactivity/1");

    const testIdElement = screen.getByTestId("AdminGameCard-Activity-1");
    expect(testIdElement).toBe(activityButton);

    expect(activityButton).toHaveTextContent("Activity");
  });

  test("displays configured purchase and selling fees", () => {
    const queryClient = new QueryClient();
    const original = gamePlusFixtures.threeGamePlus[0];
    const commonItem = {
      ...original,
      game: { ...original.game, purchaseFee: 5, sellingFee: 3 },
    };

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard
            commonItem={commonItem}
            currentUser={currentUserFixtures.adminUser}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(screen.getByText("Purchase Fee:")).toBeInTheDocument();
    expect(screen.getByText("Selling Fee:")).toBeInTheDocument();
    expect(screen.getByTestId("AdminGameCard-PurchaseFee-1")).toHaveTextContent(
      "$5",
    );
    expect(screen.getByTestId("AdminGameCard-SellingFee-1")).toHaveTextContent(
      "$3",
    );
    expect(screen.getByText("Cow Price:")).toBeInTheDocument();
    expect(screen.getByText("Milk Price:")).toBeInTheDocument();
  });

  test("displays zero purchase and selling fees when not configured", () => {
    const queryClient = new QueryClient();
    const original = gamePlusFixtures.threeGamePlus[0];
    const game = { ...original.game };
    delete game.purchaseFee;
    delete game.sellingFee;
    const commonItem = { ...original, game };

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminGameCard
            commonItem={commonItem}
            currentUser={currentUserFixtures.adminUser}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(screen.getByTestId("AdminGameCard-PurchaseFee-1")).toHaveTextContent(
      "$0",
    );
    expect(screen.getByTestId("AdminGameCard-SellingFee-1")).toHaveTextContent(
      "$0",
    );
  });
});
