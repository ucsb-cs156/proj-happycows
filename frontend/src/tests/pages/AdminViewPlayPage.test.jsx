import {
  act,
  fireEvent,
  render,
  screen,
  waitFor,
} from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter, useParams } from "react-router";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import AdminViewPlayPage from "main/pages/AdminViewPlayPage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import herdFixtures from "fixtures/herdFixtures";
import { vi } from "vitest";

vi.mock("react-router", async () => ({
  ...(await vi.importActual("react-router")),
  useParams: vi.fn(),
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

describe("AdminViewPlayPage tests", () => {
  const axiosMock = new AxiosMockAdapter(axios);
  const queryClient = new QueryClient();

  beforeEach(() => {
    const farmer = {
      gameId: 1,
      id: 1,
      totalWealth: 0,
      userId: 1,
    };
    useParams.mockReturnValue({ userId: 1, gameId: 1 });
    axiosMock.reset();
    axiosMock.resetHistory();
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.userOnly);
    axiosMock
      .onGet("/api/systemInfo")
      .reply(200, systemInfoFixtures.showingNeither);
    axiosMock
      .onGet("/api/farmer", {
        params: { userId: 1, gameId: 1 },
      })
      .reply(200, farmer);
    axiosMock.onGet("/api/game", { params: { id: 1 } }).reply(200, {
      id: 1,
      name: "Sample Game",
    });
    axiosMock.onGet("/api/game/all").reply(200, [
      {
        id: 1,
        name: "Sample Game",
      },
    ]);

    axiosMock.onGet("/api/game/plus", { params: { id: 1 } }).reply(200, {
      game: {
        id: 1,
        name: "Sample Game",
      },
      totalPlayers: 5,
      totalCows: 5,
    });
    axiosMock
      .onGet("/api/announcements/current", { params: { gameId: 1 } })
      .reply(200, []);
    axiosMock
      .onGet("/api/herds", { params: { gameId: 1, userId: 1 } })
      .reply(200, []);
    axiosMock.onPut("/api/farmer/sell").reply(200, farmer);
    axiosMock.onPut("/api/farmer/buy").reply(200, farmer);
  });

  test("renders without crashing", () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminViewPlayPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );
  });

  test("Make sure that both the Announcements and Welcome Farmer components show up", async () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminViewPlayPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByText(/Announcements/)).toBeInTheDocument();
    expect(await screen.findByTestId("GamePlay")).toBeInTheDocument();
  });

  test("Chat toggle button opens and closes the ChatPanel", async () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminViewPlayPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    await waitFor(() => {
      expect(
        screen.getByTestId("adminviewplaypage-chat-toggle"),
      ).toBeInTheDocument();
    });

    // Make sure the chat toggle button is visible
    const chatToggleButton = screen.getByTestId(
      "adminviewplaypage-chat-toggle",
    );
    expect(chatToggleButton).toBeInTheDocument();

    // Make sure the ChatPanel is not visible initially
    expect(screen.queryByTestId("ChatPanel")).not.toBeInTheDocument();

    // Click the chat toggle button to open the ChatPanel
    fireEvent.click(chatToggleButton);

    // Wait for the ChatPanel to become visible
    await waitFor(() => {
      expect(screen.getByTestId("ChatPanel")).toBeInTheDocument();
    });

    // Click the chat toggle button again to close the ChatPanel
    fireEvent.click(chatToggleButton);

    // Wait for the ChatPanel to become hidden
    await waitFor(() => {
      expect(screen.queryByTestId("ChatPanel")).not.toBeInTheDocument();
    });
  });

  test("Chat button and container have correct styles", async () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminViewPlayPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    await waitFor(() => {
      expect(
        screen.getByTestId("adminviewplaypage-chat-toggle"),
      ).toBeInTheDocument();
    });

    const chatButton = screen.getByTestId("adminviewplaypage-chat-toggle");
    const chatContainer = screen.getByTestId("adminviewplaypage-chat-div");

    // the same button that the farmer has on their own play page
    expect(screen.getByTestId("message-icon")).toHaveTextContent("💬");

    // Click the chat toggle button to open the ChatPanel
    fireEvent.click(chatButton);

    expect(await screen.findByTestId("close-icon")).toHaveTextContent("❌");

    // Check styles for the chat button
    expect(chatButton).toHaveStyle(`
  width: 60px;
  height: 60px;
  border-radius: 25%;
  position: fixed;
  bottom: 30px;
  right: 30px;
`);

    expect(["lightblue", "rgb(173, 216, 230)"]).toContain(
      chatButton.style.backgroundColor,
    );

    expect(["black", "rgb(0, 0, 0)"]).toContain(chatButton.style.color);

    // Check styles for the chat container
    expect(chatContainer).toHaveStyle(`
            width: 550px;
            position: fixed;
            bottom: 100px;
            right: 20px;
        `);
  });
  test("displays read-only banner", async () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminViewPlayPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(
      await screen.findByText(/This is a Admin Feature for/),
    ).toBeInTheDocument();
    expect(await screen.findByText(/Visiting Farmer/)).toBeInTheDocument();
    expect(await screen.findByText(/Play Page for game/)).toBeInTheDocument();

    const bannerElement = screen.getByTestId(
      "adminviewplaypage-read-only-banner",
    );

    expect(bannerElement).toHaveStyle(
      `
            background: rgb(240, 240, 240);
            padding: 10px;
            textAlign: center
            `,
    );
    expect(bannerElement).toHaveTextContent(
      "This is a Admin Feature for Phillip ConradVisiting Farmer 's Play Page for game Sample Game in Read Only Mode.",
    );
  });

  test("shows nothing about research consent (#445)", async () => {
    // Only a player can load their own decisions, and this page does not try
    axiosMock.onGet("/api/game/plus", { params: { id: 1 } }).reply(200, {
      game: { id: 1, name: "Sample Game", consentBriefingId: 8 },
      totalPlayers: 5,
      totalCows: 5,
    });
    render(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter>
          <AdminViewPlayPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByTestId("GamePlay")).toBeInTheDocument();
    await waitFor(() =>
      expect(
        axiosMock.history.get.some((request) => request.url === "/api/herds"),
      ).toBe(true),
    );
    expect(
      axiosMock.history.get.filter((request) =>
        request.url.startsWith("/api/consent"),
      ),
    ).toEqual([]);
    expect(screen.queryByText(/consent/i)).not.toBeInTheDocument();
  });

  test("renders when farmer is falsy but gamePlus is truthy", async () => {
    // Mock the response so that farmer is falsy but gamePlus is truthy
    axiosMock.onGet("/api/game/plus", { params: { id: 1 } }).reply(200, {
      game: {
        id: 1,
        name: "Sample Game",
      },
      totalPlayers: 5,
      totalCows: 5,
    });

    axiosMock
      .onGet("/api/announcements/current", {
        params: { gameId: 1 },
      })
      .reply(200, []);

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminViewPlayPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    // Ensure that the component renders without crashing
    expect(
      await screen.findByText(/This is a Admin Feature for/),
    ).toBeInTheDocument();
    expect(await screen.findByText(/Visiting Farmer/)).toBeInTheDocument();
    expect(await screen.findByText(/Play Page for game/)).toBeInTheDocument();
  });
  test("renders when farmer is truthy and gamePlus is falsy", async () => {
    axiosMock.onGet("/api/game/plus", { params: { id: 1 } }).reply(200, null);

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminViewPlayPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    // Ensure that the component renders without crashing
    expect(
      await screen.findByText(/This is a Admin Feature for/),
    ).toBeInTheDocument();
    expect(await screen.findByText(/Visiting Farmer/)).toBeInTheDocument();
    expect(await screen.findByText(/Play Page for game/)).toBeInTheDocument();
  });
  test("renders the farm when farmer and gamePlus are truthy", async () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminViewPlayPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByTestId("ManageCows")).toBeInTheDocument();
    expect(screen.getByTestId("FarmStats")).toBeInTheDocument();
    expect(screen.getByTestId("Profits")).toBeInTheDocument();
  });

  test("Dashboard button is hidden when the game's showLeaderboard is false, even though the viewer is an admin", async () => {
    // arrange: an admin viewer, so this only stays hidden if the admin
    // bypass in GameOverview is correctly disabled via emulatingStudentView
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.adminUser);

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminViewPlayPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    await screen.findByText(/This is a Admin Feature for/);

    expect(
      screen.queryByTestId("user-leaderboard-button"),
    ).not.toBeInTheDocument();
  });

  test("Dashboard button is shown when the game's showLeaderboard is true, matching what a student would see", async () => {
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.adminUser);
    axiosMock.onGet("/api/game/plus", { params: { id: 1 } }).reply(200, {
      game: {
        id: 1,
        name: "Sample Game",
        showLeaderboard: true,
      },
      totalPlayers: 5,
      totalCows: 5,
    });

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminViewPlayPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(
      await screen.findByTestId("user-leaderboard-button"),
    ).toBeInTheDocument();
  });

  test("shows current announcements for the game being viewed", async () => {
    axiosMock
      .onGet("/api/announcements/current", { params: { gameId: 1 } })
      .reply(200, [
        {
          id: 1,
          announcementText: "This is a current announcement.",
        },
      ]);

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminViewPlayPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(
      await screen.findByTestId("CurrentAnnouncements"),
    ).toBeInTheDocument();
    expect(
      await screen.findByText("This is a current announcement."),
    ).toBeInTheDocument();
  });

  test("ChatPanel is given the game's id, not the farmer's userId", async () => {
    // arrange: use distinct gameId/userId so a swapped prop is detectable
    useParams.mockReturnValue({ userId: 42, gameId: 1 });
    const farmer = {
      gameId: 1,
      id: 1,
      totalWealth: 0,
      userId: 42,
    };
    axiosMock
      .onGet("/api/farmer", { params: { userId: 42, gameId: 1 } })
      .reply(200, farmer);
    axiosMock
      .onGet("/api/announcements/current", { params: { gameId: 1 } })
      .reply(200, []);
    axiosMock
      .onGet("/api/chat/get")
      .reply(200, { content: [], totalElements: 0 });

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminViewPlayPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const chatToggleButton = await screen.findByTestId(
      "adminviewplaypage-chat-toggle",
    );
    fireEvent.click(chatToggleButton);

    await waitFor(() => {
      expect(screen.getByTestId("ChatDisplay")).toBeInTheDocument();
    });

    await waitFor(() => {
      expect(
        axiosMock.history.get.some((call) => call.url === "/api/chat/get"),
      ).toBe(true);
    });

    const chatGetCall = axiosMock.history.get.find(
      (call) => call.url === "/api/chat/get",
    );
    expect(chatGetCall.params.gameId).toBe(1);
  });

  describe("herds of the farmer being viewed", () => {
    // A new cache for each test, so that one test's herds are never shown
    // by another.
    let herdsQueryClient;

    const page = () => (
      <QueryClientProvider client={herdsQueryClient}>
        <MemoryRouter>
          <AdminViewPlayPage />
        </MemoryRouter>
      </QueryClientProvider>
    );

    const herdRequests = () =>
      axiosMock.history.get.filter((call) => call.url === "/api/herds");

    beforeEach(() => {
      herdsQueryClient = new QueryClient({
        defaultOptions: { queries: { retry: false } },
      });
    });

    test("lists the farmer's herds with their cows and health", async () => {
      axiosMock
        .onGet("/api/herds", { params: { gameId: 1, userId: 1 } })
        .reply(200, herdFixtures.severalHerds);

      render(page());

      expect(await screen.findByText("Herd #1")).toBeInTheDocument();
      expect(screen.getByText("Herd #2")).toBeInTheDocument();
      expect(screen.getByText("100.00%")).toBeInTheDocument();
      expect(screen.getByText("Total cows in herds: 10")).toBeInTheDocument();
    });

    test("asks for the herds of the farmer in the URL", async () => {
      // distinct gameId/userId so swapped parameters are detectable
      useParams.mockReturnValue({ userId: 42, gameId: 1 });
      axiosMock
        .onGet("/api/farmer", { params: { userId: 42, gameId: 1 } })
        .reply(200, { gameId: 1, id: 1, totalWealth: 0, userId: 42 });
      axiosMock
        .onGet("/api/herds", { params: { gameId: 1, userId: 42 } })
        .reply(200, [{ id: 8, herdNumber: 8, numCows: 4, health: 72.5 }]);

      render(page());

      expect(await screen.findByText("Herd #8")).toBeInTheDocument();
      expect(herdRequests().map((call) => call.params)).toEqual([
        { gameId: 1, userId: 42 },
      ]);
    });

    test("shows the empty state for a farmer with no herds", async () => {
      render(page());

      expect(
        await screen.findByText("You have no herds yet."),
      ).toBeInTheDocument();
      expect(screen.getByText("Total cows in herds: 0")).toBeInTheDocument();
    });

    test("shows a loading state until the herd request completes", async () => {
      let respond;
      axiosMock.onGet("/api/herds", { params: { gameId: 1, userId: 1 } }).reply(
        () =>
          new Promise((resolve) => {
            respond = resolve;
          }),
      );

      render(page());

      expect(await screen.findByText("Loading herds...")).toBeInTheDocument();
      expect(
        screen.queryByText("You have no herds yet."),
      ).not.toBeInTheDocument();
      await waitFor(() => expect(respond).toBeTypeOf("function"));
      await act(async () => {
        respond([200, []]);
      });
      expect(
        await screen.findByText("You have no herds yet."),
      ).toBeInTheDocument();
    });

    test("can retry a failed herd request", async () => {
      // If the page did not turn retries off for herds, the failed request
      // below would be sent three times, not once.
      herdsQueryClient.setDefaultOptions({
        queries: { retry: 2, retryDelay: 0 },
      });
      axiosMock
        .onGet("/api/herds", { params: { gameId: 1, userId: 1 } })
        .reply(500, {});

      render(page());

      expect(
        await screen.findByText("Unable to load your herds."),
      ).toBeInTheDocument();
      expect(herdRequests()).toHaveLength(1);

      axiosMock
        .onGet("/api/herds", { params: { gameId: 1, userId: 1 } })
        .reply(200, [{ id: 9, herdNumber: 9, numCows: 2, health: 80 }]);
      fireEvent.click(screen.getByRole("button", { name: "Retry" }));

      expect(await screen.findByText("Herd #9")).toBeInTheDocument();
      expect(
        screen.queryByText("Unable to load your herds."),
      ).not.toBeInTheDocument();
    });

    test("keeps different farmers' herds in separate caches", async () => {
      const firstFarmersHerds = [
        { id: 8, herdNumber: 8, numCows: 4, health: 72 },
      ];
      const secondFarmersHerds = [
        { id: 9, herdNumber: 9, numCows: 6, health: 88 },
      ];
      axiosMock
        .onGet("/api/herds", { params: { gameId: 1, userId: 1 } })
        .reply(200, firstFarmersHerds);
      const view = render(page());
      expect(await screen.findByText("Herd #8")).toBeInTheDocument();

      useParams.mockReturnValue({ userId: 42, gameId: 1 });
      axiosMock
        .onGet("/api/farmer", { params: { userId: 42, gameId: 1 } })
        .reply(200, { gameId: 1, id: 1, totalWealth: 0, userId: 42 });
      axiosMock
        .onGet("/api/herds", { params: { gameId: 1, userId: 42 } })
        .reply(200, secondFarmersHerds);
      view.rerender(page());

      expect(await screen.findByText("Herd #9")).toBeInTheDocument();
      expect(screen.queryByText("Herd #8")).not.toBeInTheDocument();
      expect(screen.getByText("Total cows in herds: 6")).toBeInTheDocument();
      expect(
        herdsQueryClient
          .getQueryCache()
          .getAll()
          .map((query) => query.state.data),
      ).toEqual(
        expect.arrayContaining([firstFarmersHerds, secondFarmersHerds]),
      );
    });

    test("does not ask for herds, or show the herd list, when the farmer cannot be loaded", async () => {
      axiosMock
        .onGet("/api/farmer", { params: { userId: 1, gameId: 1 } })
        .reply(404, {});

      render(page());

      await waitFor(() =>
        expect(
          herdsQueryClient.getQueryState([
            "/api/farmer",
            { gameId: 1, userId: 1 },
          ])?.status,
        ).toBe("error"),
      );
      expect(screen.queryByTestId("HerdList")).not.toBeInTheDocument();
      expect(herdRequests()).toHaveLength(0);
    });
  });

  describe("shows what the farmer sees", () => {
    let freshQueryClient;

    const page = () => (
      <QueryClientProvider client={freshQueryClient}>
        <MemoryRouter>
          <AdminViewPlayPage />
        </MemoryRouter>
      </QueryClientProvider>
    );

    const farmerWith = (fields) => ({
      gameId: 1,
      id: 1,
      userId: 1,
      totalWealth: 0,
      ...fields,
    });

    beforeEach(() => {
      freshQueryClient = new QueryClient({
        defaultOptions: { queries: { retry: false } },
      });
    });

    test.each([
      [100, "PlayPageBackground-Smiling", "Smiling cow"],
      [60, "PlayPageBackground-Neutral", "Cow with a straight face"],
      [30, "PlayPageBackground-Frowning", "Frowning cow"],
      [10, "PlayPageBackground-Dead", "Cow with x's for eyes"],
    ])(
      "with cow health %p, the background is %s and Farm Stats has the same cow",
      async (cowHealth, picture, face) => {
        axiosMock
          .onGet("/api/farmer", { params: { userId: 1, gameId: 1 } })
          .reply(200, farmerWith({ cowHealth }));

        render(page());

        await waitFor(() =>
          expect(
            screen.getByTestId("adminviewplaypage-div").style.backgroundImage,
          ).toContain(picture),
        );
        expect(screen.getByTestId("FarmStats-cowFace")).toHaveAttribute(
          "alt",
          face,
        );
      },
    );

    test("cannot buy or sell", async () => {
      render(page());

      expect(
        await screen.findByTestId("ManageCows-ViewOnly"),
      ).toBeInTheDocument();
      expect(screen.queryByTestId("buy-cow-button")).not.toBeInTheDocument();
      expect(screen.queryByTestId("sell-cow-button")).not.toBeInTheDocument();
    });

    test("does not count as a visit by the farmer", async () => {
      render(page());

      await screen.findByTestId("ManageCows-ViewOnly");
      expect(axiosMock.history.post).toHaveLength(0);
    });

    test("never shows one farmer's wealth on another farmer's page", async () => {
      axiosMock
        .onGet("/api/farmer", { params: { userId: 1, gameId: 1 } })
        .reply(200, farmerWith({ username: "Ann", totalWealth: 111 }));
      axiosMock
        .onGet("/api/farmer", { params: { userId: 42, gameId: 1 } })
        .reply(404, {});
      const view = render(page());
      expect(
        await screen.findByText("💰 Total Wealth: $111.00"),
      ).toBeInTheDocument();

      useParams.mockReturnValue({ userId: 42, gameId: 1 });
      view.rerender(page());

      await waitFor(() =>
        expect(
          axiosMock.history.get.some(
            (call) => call.url === "/api/farmer" && call.params.userId === 42,
          ),
        ).toBe(true),
      );
      expect(screen.queryByText(/Total Wealth/)).not.toBeInTheDocument();
      expect(screen.queryByText("Ann")).not.toBeInTheDocument();
    });
  });
});
