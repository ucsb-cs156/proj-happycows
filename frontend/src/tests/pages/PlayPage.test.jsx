import {
  act,
  fireEvent,
  render,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter, Route, Routes } from "react-router";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import PlayPage from "main/pages/PlayPage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import { vi } from "vitest";

let mockParams = { gameId: 1 };
vi.mock("react-router", async () => ({
  ...(await vi.importActual("react-router")),
  useParams: () => mockParams,
}));

const mockToast = vi.fn();
vi.mock("react-toastify", async () => {
  const originalModule = await vi.importActual("react-toastify");
  const toast = vi.fn((x) => mockToast(x));
  toast.error = vi.fn((x) => mockToast(x));
  toast.warn = vi.fn((x) => mockToast(x));
  toast.success = vi.fn((x) => mockToast(x));

  return {
    __esModule: true,
    ...originalModule,
    toast,
  };
});

describe("PlayPage tests", () => {
  const axiosMock = new AxiosMockAdapter(axios);
  let queryClient;
  let currentAnnouncements;

  const defaultFarmer = {
    gameId: 1,
    id: 1,
    totalWealth: 0,
    userId: 1,
    showChat: true,
  };

  const defaultGamePlus = {
    game: {
      id: 1,
      name: "Sample Game",
      showChat: true,
      hidden: false,
    },
    totalPlayers: 5,
    totalCows: 5,
  };

  const setupDefaultMocks = ({
    currentUser = apiCurrentUserFixtures.userOnly,
    systemInfo = systemInfoFixtures.showingNeither,
    farmerResponse = { status: 200, body: defaultFarmer },
    gamePlus = defaultGamePlus,
    herds = [],
    gameAll = [
      {
        id: 1,
        name: "Sample Game",
        hidden: false,
      },
    ],
  } = {}) => {
    axiosMock.reset();
    axiosMock.resetHistory();

    axiosMock.onGet("/api/currentUser").reply(200, currentUser);

    axiosMock.onGet("/api/systemInfo").reply(200, systemInfo);

    axiosMock
      .onGet("/api/farmer/forcurrentuser", {
        params: { gameId: 1 },
      })
      .reply(farmerResponse.status, farmerResponse.body);

    axiosMock.onGet("/api/game", { params: { id: 1 } }).reply(200, {
      id: 1,
      name: "Sample Game",
    });

    axiosMock.onGet("/api/game/all").reply(200, gameAll);

    axiosMock
      .onGet("/api/game/plus", {
        params: { id: 1 },
      })
      .reply(200, gamePlus);

    axiosMock
      .onGet("/api/announcements/current")
      .reply(() => [200, currentAnnouncements]);

    axiosMock
      .onGet("/api/herds/forcurrentuser", { params: { gameId: 1 } })
      .reply(200, herds);

    axiosMock.onPut("/api/farmer/sell").reply(200, farmerResponse.body);
    axiosMock.onPut("/api/farmer/buy").reply(200, farmerResponse.body);

    axiosMock.onPost("/api/farmeractivity/pageview").reply(200);
  };

  const renderPage = () => {
    return render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <PlayPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );
  };

  beforeEach(() => {
    queryClient = new QueryClient({
      defaultOptions: {
        queries: {
          retry: false,
        },
      },
    });

    currentAnnouncements = [];
    mockParams = { gameId: 1 };
    setupDefaultMocks();
  });

  describe("a game with a consent briefing (#444)", () => {
    const gamePlus = {
      ...defaultGamePlus,
      game: { ...defaultGamePlus.game, consentBriefingId: 8 },
    };

    const renderWithRoutes = () =>
      render(
        <QueryClientProvider client={queryClient}>
          <MemoryRouter initialEntries={["/play/1"]}>
            <Routes>
              <Route path="/play/:gameId" element={<PlayPage />} />
              <Route
                path="/game/:gameId/consent-briefing"
                element={<p>The consent page</p>}
              />
            </Routes>
          </MemoryRouter>
        </QueryClientProvider>,
      );

    const decisionAbout = (briefingId) => ({
      id: 20,
      gameId: 1,
      consentBriefing: { id: briefingId },
      agreed: false,
    });

    test("asks a player in the game who has not answered its briefing", async () => {
      setupDefaultMocks({ gamePlus });
      axiosMock
        .onGet("/api/consent-decisions/mine")
        .reply(200, [decisionAbout(7)]);

      renderWithRoutes();

      expect(await screen.findByText("The consent page")).toBeInTheDocument();
    });

    test("lets a player who has answered its briefing play", async () => {
      setupDefaultMocks({
        gamePlus,
        herds: [{ id: 8, herdNumber: 8, numCows: 4, health: 72 }],
      });
      axiosMock
        .onGet("/api/consent-decisions/mine")
        .reply(200, [decisionAbout(8)]);

      renderWithRoutes();

      expect(
        await screen.findByText("Total cows in herds: 4"),
      ).toBeInTheDocument();
      await waitFor(() =>
        expect(
          axiosMock.history.get.some(
            (request) => request.url === "/api/consent-decisions/mine",
          ),
        ).toBe(true),
      );
      expect(screen.queryByText("The consent page")).not.toBeInTheDocument();
    });

    test("does not ask before the player's decisions have loaded", async () => {
      setupDefaultMocks({
        gamePlus,
        herds: [{ id: 8, herdNumber: 8, numCows: 4, health: 72 }],
      });
      axiosMock
        .onGet("/api/consent-decisions/mine")
        .reply(() => new Promise(() => {}));

      renderWithRoutes();

      expect(
        await screen.findByText("Total cows in herds: 4"),
      ).toBeInTheDocument();
      expect(screen.queryByText("The consent page")).not.toBeInTheDocument();
    });

    test("does not ask about a hidden game, even if the decisions are known", async () => {
      setupDefaultMocks({
        gamePlus: { ...gamePlus, game: { ...gamePlus.game, hidden: true } },
      });
      queryClient.setQueryData(["/api/consent-decisions/mine"], []);

      renderWithRoutes();

      expect(
        await screen.findByText(
          "This game has been hidden by the site administrator.",
        ),
      ).toBeInTheDocument();
      expect(screen.queryByText("The consent page")).not.toBeInTheDocument();
    });

    test("does not ask about a game without a briefing, even if the decisions are known", async () => {
      setupDefaultMocks({
        herds: [{ id: 8, herdNumber: 8, numCows: 4, health: 72 }],
      });
      queryClient.setQueryData(["/api/consent-decisions/mine"], []);

      renderWithRoutes();

      expect(
        await screen.findByText("Total cows in herds: 4"),
      ).toBeInTheDocument();
      expect(screen.queryByText("The consent page")).not.toBeInTheDocument();
    });

    test("does not ask somebody who is not in the game", async () => {
      setupDefaultMocks({
        gamePlus,
        currentUser: {
          ...apiCurrentUserFixtures.userOnly,
          user: { ...apiCurrentUserFixtures.userOnly.user, game: [] },
        },
      });

      renderWithRoutes();

      expect(
        await screen.findByText("You have yet to join this game!"),
      ).toBeInTheDocument();
      expect(
        axiosMock.history.get.some(
          (request) => request.url === "/api/consent-decisions/mine",
        ),
      ).toBe(false);
    });
  });

  test("does not load consent decisions for a game without a briefing", async () => {
    renderPage();

    // the herds are loaded only once the player is known to be in the game
    await waitFor(() =>
      expect(
        axiosMock.history.get.some(
          (request) => request.url === "/api/herds/forcurrentuser",
        ),
      ).toBe(true),
    );
    expect(
      axiosMock.history.get.some(
        (request) => request.url === "/api/consent-decisions/mine",
      ),
    ).toBe(false);
  });

  test("loads herds for the current game", async () => {
    axiosMock
      .onGet("/api/herds/forcurrentuser", { params: { gameId: 1 } })
      .reply(200, [{ id: 8, herdNumber: 8, numCows: 4, health: 72.5 }]);
    renderPage();
    expect(
      await screen.findByText("Herd #8", {}, { timeout: 3000 }),
    ).toBeInTheDocument();
    expect(screen.getByText("Total cows in herds: 4")).toBeInTheDocument();
    expect(screen.getByText("72.50%")).toBeInTheDocument();
    expect(
      axiosMock.history.get.find(
        (call) => call.url === "/api/herds/forcurrentuser",
      ).params,
    ).toEqual({ gameId: 1 });
  });

  test("keeps different games' herds in separate caches", async () => {
    axiosMock
      .onGet("/api/herds/forcurrentuser", { params: { gameId: 1 } })
      .reply(200, [{ id: 8, herdNumber: 8, numCows: 4, health: 72 }]);
    const view = renderPage();
    expect(await screen.findByText("Herd #8")).toBeInTheDocument();
    mockParams = { gameId: 0 };
    axiosMock
      .onGet("/api/farmer/forcurrentuser", { params: { gameId: 0 } })
      .reply(200, { ...defaultFarmer, gameId: 0 });
    axiosMock.onGet("/api/game/plus", { params: { id: 0 } }).reply(200, {
      ...defaultGamePlus,
      game: { ...defaultGamePlus.game, id: 0 },
    });
    axiosMock
      .onGet("/api/herds/forcurrentuser", { params: { gameId: 0 } })
      .reply(200, [{ id: 9, herdNumber: 9, numCows: 6, health: 88 }]);
    view.rerender(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <PlayPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );
    expect(await screen.findByText("Herd #9")).toBeInTheDocument();
    expect(screen.queryByText("Herd #8")).not.toBeInTheDocument();
    expect(screen.getByText("Total cows in herds: 6")).toBeInTheDocument();
    // Navigating must retain two independent cached lists, not overwrite one
    // shared entry even if the new game happens to trigger another fetch.
    expect(
      queryClient
        .getQueryCache()
        .getAll()
        .map((query) => query.state.data),
    ).toEqual(
      expect.arrayContaining([
        [{ id: 8, herdNumber: 8, numCows: 4, health: 72 }],
        [{ id: 9, herdNumber: 9, numCows: 6, health: 88 }],
      ]),
    );
    expect(
      axiosMock.history.get
        .filter((call) => call.url === "/api/herds/forcurrentuser")
        .map((call) => call.params.gameId),
    ).toContain(0);
  });

  test("shows a loading state until the herd request completes", async () => {
    let respond;
    axiosMock
      .onGet("/api/herds/forcurrentuser", { params: { gameId: 1 } })
      .reply(
        () =>
          new Promise((resolve) => {
            respond = resolve;
          }),
      );
    renderPage();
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
    queryClient.setDefaultOptions({ queries: { retry: 2, retryDelay: 0 } });
    axiosMock
      .onGet("/api/herds/forcurrentuser", { params: { gameId: 1 } })
      .reply(500, {});
    renderPage();
    expect(
      await screen.findByText("Unable to load your herds."),
    ).toBeInTheDocument();
    axiosMock
      .onGet("/api/herds/forcurrentuser", { params: { gameId: 1 } })
      .reply(200, [{ id: 9, herdNumber: 9, numCows: 2, health: 80 }]);
    expect(
      axiosMock.history.get.filter(
        (call) => call.url === "/api/herds/forcurrentuser",
      ),
    ).toHaveLength(1);
    fireEvent.click(screen.getByRole("button", { name: "Retry" }));
    expect(await screen.findByText("Herd #9")).toBeInTheDocument();
    expect(
      screen.queryByText("Unable to load your herds."),
    ).not.toBeInTheDocument();
  });

  const submitSell = async () => {
    fireEvent.change(await screen.findByTestId("sell-herds-modal-input-1"), {
      target: { value: "1" },
    });
    fireEvent.click(screen.getByTestId("sell-herds-modal-submit"));
  };

  test.each(["buy", "sell"])(
    "refreshes herds and money after %s",
    async (action) => {
      axiosMock
        .onGet("/api/herds/forcurrentuser", { params: { gameId: 1 } })
        .reply(200, [{ id: 1, herdNumber: 1, numCows: 2, health: 80 }]);
      renderPage();
      expect(
        await screen.findByText("Total cows in herds: 2"),
      ).toBeInTheDocument();
      axiosMock
        .onGet("/api/herds/forcurrentuser", { params: { gameId: 1 } })
        .reply(200, [{ id: 1, herdNumber: 1, numCows: 3, health: 90 }]);
      axiosMock
        .onGet("/api/farmer/forcurrentuser", { params: { gameId: 1 } })
        .reply(200, { ...defaultFarmer, totalWealth: 123 });
      fireEvent.click(screen.getByTestId(`${action}-cow-button`));
      if (action === "sell") {
        await submitSell();
      } else {
        fireEvent.click(await screen.findByTestId("buy-cows-modal-submit"));
      }
      expect(
        await screen.findByText("Total cows in herds: 3"),
      ).toBeInTheDocument();
      expect(
        await screen.findByText(/Total Wealth: \$123.00/),
      ).toBeInTheDocument();
    },
  );

  test("refreshes herd health while the page stays open", async () => {
    vi.useFakeTimers();
    try {
      await act(async () => {
        renderPage();
        await vi.advanceTimersByTimeAsync(100);
      });
      await act(async () => {
        await vi.advanceTimersByTimeAsync(100);
      });
      expect(screen.getByText("You have no herds yet.")).toBeInTheDocument();
      axiosMock
        .onGet("/api/herds/forcurrentuser", { params: { gameId: 1 } })
        .reply(200, [{ id: 5, herdNumber: 5, numCows: 3, health: 41 }]);
      await act(async () => {
        await vi.advanceTimersByTimeAsync(10000);
      });
      await act(async () => {
        await vi.advanceTimersByTimeAsync(1);
      });
      expect(screen.getByText("41.00%")).toBeInTheDocument();
    } finally {
      vi.useRealTimers();
    }
  });

  test("refreshes Farm Stats and the cow picture after a background health update", async () => {
    const farmerAt = (cowHealth) => ({
      ...defaultFarmer,
      cowHealth,
      numOfCows: 3,
      cowsBought: 3,
      cowsSold: 0,
      cowDeaths: 0,
    });
    setupDefaultMocks({
      farmerResponse: { status: 200, body: farmerAt(100) },
      herds: [{ id: 5, herdNumber: 1, numCows: 3, health: 100 }],
    });
    vi.useFakeTimers();
    try {
      await act(async () => {
        renderPage();
        await vi.advanceTimersByTimeAsync(100);
      });
      await act(async () => {
        await vi.advanceTimersByTimeAsync(100);
      });
      expect(screen.getByText("❤️ Cow Health: 100%")).toBeInTheDocument();
      expect(
        screen.getByTestId("playpage-div").style.backgroundImage,
      ).toContain("PlayPageBackground-Smiling");
      expect(screen.getByTestId("FarmStats-cowFace")).toHaveAttribute(
        "alt",
        "Smiling cow",
      );
      expect(screen.getByTestId("HerdList-cowFace-1")).toHaveAttribute(
        "alt",
        "Smiling cow",
      );

      // The daily health job runs while the page stays open: no buy, sell,
      // or reload happens before the next poll.
      axiosMock
        .onGet("/api/farmer/forcurrentuser", { params: { gameId: 1 } })
        .reply(200, farmerAt(10));
      axiosMock
        .onGet("/api/herds/forcurrentuser", { params: { gameId: 1 } })
        .reply(200, [{ id: 5, herdNumber: 1, numCows: 3, health: 10 }]);
      await act(async () => {
        await vi.advanceTimersByTimeAsync(10000);
      });
      await act(async () => {
        await vi.advanceTimersByTimeAsync(1);
      });

      expect(screen.getByText("10.00%")).toBeInTheDocument();
      expect(screen.getByText("❤️ Cow Health: 10%")).toBeInTheDocument();
      expect(
        screen.getByTestId("playpage-div").style.backgroundImage,
      ).toContain("PlayPageBackground-Dead");
      // The small cows change with the background (#457).
      expect(screen.getByTestId("FarmStats-cowFace")).toHaveAttribute(
        "alt",
        "Cow with x's for eyes",
      );
      expect(screen.getByTestId("HerdList-cowFace-1")).toHaveAttribute(
        "alt",
        "Cow with x's for eyes",
      );
    } finally {
      vi.useRealTimers();
    }
  });

  test("does not keep re-requesting the farmer after it fails to load", async () => {
    setupDefaultMocks({ farmerResponse: { status: 500, body: {} } });
    vi.useFakeTimers();
    try {
      await act(async () => {
        renderPage();
        await vi.advanceTimersByTimeAsync(100);
      });
      await act(async () => {
        await vi.advanceTimersByTimeAsync(30000);
      });
      expect(
        axiosMock.history.get.filter(
          (call) => call.url === "/api/farmer/forcurrentuser",
        ),
      ).toHaveLength(1);
    } finally {
      vi.useRealTimers();
    }
  });

  test("does not request or display herds for a game the user has not joined", async () => {
    setupDefaultMocks({
      currentUser: {
        ...apiCurrentUserFixtures.userOnly,
        user: { ...apiCurrentUserFixtures.userOnly.user, game: [] },
      },
    });
    renderPage();
    expect(
      await screen.findByText("You have yet to join this game!"),
    ).toBeInTheDocument();
    expect(screen.queryByTestId("HerdList")).not.toBeInTheDocument();
    expect(
      axiosMock.history.get.filter(
        (call) => call.url === "/api/herds/forcurrentuser",
      ),
    ).toHaveLength(0);
  });

  test("renders without crashing", async () => {
    renderPage();

    await waitFor(() => {
      expect(screen.getByTestId("gamePlay-title")).toBeInTheDocument();
    });

    for (const testId of ["GameOverview", "ManageCows", "playpage-chat-div"]) {
      expect(screen.getByTestId(testId)).toBeInTheDocument();
    }

    expect(
      screen.queryByText(
        "This game has been hidden by the site administrator.",
      ),
    ).not.toBeInTheDocument();
  });

  test("records a page-view activity for this game on navigation", async () => {
    renderPage();

    await waitFor(() => {
      expect(
        axiosMock.history.post.some(
          (call) => call.url === "/api/farmeractivity/pageview",
        ),
      ).toBe(true);
    });

    const pageViewCall = axiosMock.history.post.find(
      (call) => call.url === "/api/farmeractivity/pageview",
    );
    expect(pageViewCall.params).toEqual({ gameId: 1 });

    // Fires exactly once for this navigation, not once per render.
    const pageViewCalls = axiosMock.history.post.filter(
      (call) => call.url === "/api/farmeractivity/pageview",
    );
    expect(pageViewCalls.length).toBe(1);
  });

  test("does not record a page-view activity when gameId is missing", async () => {
    mockParams = {};
    renderPage();

    await waitFor(() => {
      expect(
        axiosMock.history.get.some((call) => call.url === "/api/currentUser"),
      ).toBe(true);
    });

    expect(
      axiosMock.history.post.some(
        (call) => call.url === "/api/farmeractivity/pageview",
      ),
    ).toBe(false);
  });

  test("cannot join hidden game", async () => {
    setupDefaultMocks({
      gameAll: [
        {
          id: 1,
          name: "Sample Game",
          hidden: true,
        },
      ],
      gamePlus: {
        game: {
          id: 1,
          name: "Sample Game",
          showChat: true,
          hidden: true,
        },
        totalPlayers: 5,
        totalCows: 5,
      },
    });

    renderPage();

    await waitFor(() => {
      expect(
        screen.getByText(
          "This game has been hidden by the site administrator.",
        ),
      ).toBeInTheDocument();
    });

    for (const testId of [
      "gamePlay-title",
      "GameOverview",
      "ManageCows",
      "playpage-chat-div",
    ]) {
      expect(screen.queryByTestId(testId)).not.toBeInTheDocument();
    }
  });

  test("click buy button", async () => {
    renderPage();

    expect(await screen.findByTestId("buy-cow-button")).toBeInTheDocument();
    expect(
      screen.queryByText("This game does not exist!"),
    ).not.toBeInTheDocument();

    const buyCowButton = screen.getByTestId("buy-cow-button");
    fireEvent.click(buyCowButton);

    const modalBuy = await screen.findByTestId("buy-cows-modal");
    expect(modalBuy).toBeInTheDocument();

    const submitModalButton = screen.getByTestId("buy-cows-modal-submit");
    fireEvent.click(submitModalButton);

    await waitFor(() => expect(axiosMock.history.put.length).toBe(1));
  });

  test("buying one cow sends numCows and shows a singular success toast", async () => {
    mockToast.mockClear();
    renderPage();

    fireEvent.click(await screen.findByTestId("buy-cow-button"));
    await screen.findByTestId("buy-cows-modal");
    fireEvent.click(screen.getByTestId("buy-cows-modal-submit"));

    await waitFor(() => expect(axiosMock.history.put.length).toBe(1));
    expect(axiosMock.history.put[0].url).toBe("/api/farmer/buy");
    expect(axiosMock.history.put[0].params).toEqual({ gameId: 1, numCows: 1 });
    expect(JSON.parse(axiosMock.history.put[0].data)).toEqual(defaultFarmer);
    await waitFor(() =>
      expect(mockToast).toHaveBeenCalledWith("You bought 1 cow!"),
    );
    // A successful buy refetches the herds so the new herd appears.
    await waitFor(() =>
      expect(
        axiosMock.history.get.filter(
          (req) => req.url === "/api/herds/forcurrentuser",
        ).length,
      ).toBeGreaterThanOrEqual(2),
    );
  });

  test("buying several cows sends the entered quantity and shows a plural success toast", async () => {
    mockToast.mockClear();
    renderPage();

    fireEvent.click(await screen.findByTestId("buy-cow-button"));
    await screen.findByTestId("buy-cows-modal");
    fireEvent.change(screen.getByTestId("buy-cows-modal-input"), {
      target: { value: "3" },
    });
    fireEvent.click(screen.getByTestId("buy-cows-modal-submit"));

    await waitFor(() => expect(axiosMock.history.put.length).toBe(1));
    expect(axiosMock.history.put[0].params).toEqual({
      gameId: 1,
      numCows: "3",
    });
    await waitFor(() =>
      expect(mockToast).toHaveBeenCalledWith("You bought 3 cows!"),
    );
  });

  test("no success toast is shown when buying fails", async () => {
    mockToast.mockClear();
    renderPage();
    axiosMock
      .onPut("/api/farmer/buy")
      .reply(400, { message: "You need more money!" });

    fireEvent.click(await screen.findByTestId("buy-cow-button"));
    await screen.findByTestId("buy-cows-modal");
    fireEvent.click(screen.getByTestId("buy-cows-modal-submit"));

    await waitFor(() =>
      expect(mockToast).toHaveBeenCalledWith("You need more money!"),
    );
    expect(mockToast).not.toHaveBeenCalledWith(
      expect.stringContaining("You bought"),
    );
  });

  test("click sell button opens the herd sell window and sends per-herd counts", async () => {
    setupDefaultMocks({
      gamePlus: {
        ...defaultGamePlus,
        game: { ...defaultGamePlus.game, cowPrice: 10, sellingFee: 1 },
      },
    });
    axiosMock
      .onGet("/api/herds/forcurrentuser", { params: { gameId: 1 } })
      .reply(200, [{ id: 1, herdNumber: 1, numCows: 2, health: 80 }]);
    renderPage();

    fireEvent.click(await screen.findByTestId("sell-cow-button"));

    expect(await screen.findByTestId("sell-herds-modal")).toBeInTheDocument();
    expect(screen.queryByTestId("buy-cows-modal")).not.toBeInTheDocument();
    expect(screen.getByTestId("sell-herds-modal-total")).toHaveTextContent(
      "Total sale value: $0.00",
    );

    fireEvent.change(screen.getByTestId("sell-herds-modal-input-1"), {
      target: { value: "1" },
    });
    // 1 cow * ($10 * 80% health - $1 selling fee)
    expect(screen.getByTestId("sell-herds-modal-total")).toHaveTextContent(
      "Total sale value: $7.00",
    );
    fireEvent.click(screen.getByTestId("sell-herds-modal-submit"));

    await waitFor(() => expect(axiosMock.history.put.length).toBe(1));
    const put = axiosMock.history.put[0];
    expect(put.url).toBe("/api/farmer/sell");
    expect(put.params).toEqual({ gameId: 1 });
    expect(JSON.parse(put.data)).toEqual({ 1: 1 });
    await waitFor(() =>
      expect(screen.queryByTestId("sell-herds-modal")).not.toBeInTheDocument(),
    );
  });

  test("sell window closes when cancel is clicked", async () => {
    renderPage();

    fireEvent.click(await screen.findByTestId("sell-cow-button"));
    expect(await screen.findByTestId("sell-herds-modal")).toBeInTheDocument();

    fireEvent.click(screen.getByTestId("sell-herds-modal-cancel"));

    await waitFor(() =>
      expect(screen.queryByTestId("sell-herds-modal")).not.toBeInTheDocument(),
    );
    expect(axiosMock.history.put.length).toBe(0);
  });

  test("buy window does not show the herd sell window", async () => {
    renderPage();

    fireEvent.click(await screen.findByTestId("buy-cow-button"));

    expect(await screen.findByTestId("buy-cows-modal")).toBeInTheDocument();
    expect(screen.queryByTestId("sell-herds-modal")).not.toBeInTheDocument();
  });

  test("Make sure that both the Announcements and Welcome Farmer components show up", async () => {
    renderPage();

    expect(await screen.findByText(/Announcements/)).toBeInTheDocument();
    expect(await screen.findByTestId("GamePlay")).toBeInTheDocument();
  });

  test("Make sure div has correct attributes", async () => {
    renderPage();

    const div = screen.getByTestId("playpage-div");
    // The picture stays its normal size at the top and grass green fills the
    // rest of the page, so a long herd list doesn't zoom the picture in.
    expect(div.style.backgroundColor).toBe("rgb(106, 174, 118)");
    expect(div.style.backgroundSize).toBe("100%");
    expect(div.style.backgroundRepeat).toBe("no-repeat");
    expect(div.style.backgroundPosition).toBe("center top");
    expect(div.style.minHeight).toBe("100vh");
    expect(div.style.backgroundImage).toContain(
      "/src/assets/PlayPageBackground.jpg",
    );
  });

  test.each([
    [98, "PlayPageBackground-Smiling"],
    [60, "PlayPageBackground-Neutral"],
    [30, "PlayPageBackground-Frowning"],
    [10, "PlayPageBackground-Dead"],
  ])(
    "Background changes with cow health (%p -> %s)",
    async (cowHealth, expectedName) => {
      setupDefaultMocks({
        farmerResponse: {
          status: 200,
          body: { ...defaultFarmer, cowHealth, numOfCows: 1 },
        },
      });
      renderPage();

      await waitFor(() => {
        expect(
          screen.getByTestId("playpage-div").style.backgroundImage,
        ).toContain(expectedName);
      });
    },
  );

  test("with herds at different health, the background follows the Farm Stats average", async () => {
    // Herd #1 alone would be Dead and Herd #2 alone Smiling; the farm's
    // average (shown in Farm Stats) is 60%, so the page uses Neutral.
    setupDefaultMocks({
      farmerResponse: {
        status: 200,
        body: {
          ...defaultFarmer,
          cowHealth: 60,
          numOfCows: 3,
          cowsBought: 3,
          cowsSold: 0,
          cowDeaths: 0,
        },
      },
      herds: [
        { id: 11, herdNumber: 1, numCows: 1, health: 20 },
        { id: 12, herdNumber: 2, numCows: 2, health: 80 },
      ],
    });
    renderPage();

    expect(await screen.findByText("Herd #2")).toBeInTheDocument();
    expect(screen.getByText("❤️ Cow Health: 60%")).toBeInTheDocument();
    expect(screen.getByTestId("playpage-div").style.backgroundImage).toContain(
      "PlayPageBackground-Neutral",
    );
    // Farm Stats has the same cow as the background, and each herd has its
    // own (#457).
    expect(screen.getByTestId("FarmStats-cowFace")).toHaveAttribute(
      "alt",
      "Cow with a straight face",
    );
    expect(screen.getByTestId("HerdList-cowFace-1")).toHaveAttribute(
      "alt",
      "Cow with x's for eyes",
    );
    expect(screen.getByTestId("HerdList-cowFace-2")).toHaveAttribute(
      "alt",
      "Smiling cow",
    );
  });

  test("a farmer with no cows sees the page without crashing", async () => {
    setupDefaultMocks({
      farmerResponse: {
        status: 200,
        body: {
          ...defaultFarmer,
          cowHealth: 100,
          numOfCows: 0,
          cowsBought: 0,
          cowsSold: 0,
          cowDeaths: 0,
        },
      },
    });
    renderPage();

    expect(
      await screen.findByText("You have no herds yet."),
    ).toBeInTheDocument();
    expect(screen.getByTestId("playpage-div").style.backgroundImage).toContain(
      "PlayPageBackground-Smiling",
    );
  });

  test("Chat toggle button opens and closes the ChatPanel", async () => {
    renderPage();

    await waitFor(() => {
      expect(screen.getByTestId("playpage-chat-toggle")).toBeInTheDocument();
    });

    const chatToggleButton = screen.getByTestId("playpage-chat-toggle");
    expect(chatToggleButton).toBeInTheDocument();

    expect(screen.queryByTestId("ChatPanel")).not.toBeInTheDocument();

    fireEvent.click(chatToggleButton);

    await waitFor(() => {
      expect(screen.getByTestId("ChatPanel")).toBeInTheDocument();
    });

    fireEvent.click(chatToggleButton);

    await waitFor(() => {
      expect(screen.queryByTestId("ChatPanel")).not.toBeInTheDocument();
    });
  });

  test("Chat button and container have correct styles", async () => {
    renderPage();

    await waitFor(() => {
      expect(screen.getByTestId("playpage-chat-toggle")).toBeInTheDocument();
    });

    const chatButton = screen.getByTestId("playpage-chat-toggle");
    const chatContainer = screen.getByTestId("playpage-chat-div");

    expect(chatButton).toHaveTextContent("💬");

    const messageIcon = screen.getByTestId("message-icon");
    expect(messageIcon).toHaveStyle("font-family: Arial, sans-serif;");
    expect(messageIcon).toHaveStyle("font-size: 30px;");

    fireEvent.click(chatButton);

    await waitFor(() => {
      expect(chatButton).toHaveTextContent("❌");
    });

    const closeIcon = screen.getByTestId("close-icon");
    expect(closeIcon).toHaveStyle("font-family: Arial, sans-serif;");
    expect(closeIcon).toHaveStyle("font-size: 30px;");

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

    expect(chatContainer).toHaveStyle(`
      width: 550px;
      position: fixed;
      bottom: 100px;
      right: 20px;
    `);
  });

  test("Buy and Sell Cows Modal is Closed by Default", () => {
    renderPage();

    expect(screen.queryByTestId("buy-cows-modal")).not.toBeInTheDocument();
  });

  test("Buy and Sell Cows Modal closes when close button is clicked", async () => {
    renderPage();

    expect(await screen.findByTestId("buy-cow-button")).toBeInTheDocument();

    fireEvent.click(screen.getByTestId("buy-cow-button"));

    expect(await screen.findByTestId("buy-cows-modal")).toBeInTheDocument();

    fireEvent.click(
      within(screen.getByTestId("buy-cows-modal")).getByRole("button", {
        name: "Close",
      }),
    );

    await waitFor(() => {
      expect(screen.queryByTestId("buy-cows-modal")).not.toBeInTheDocument();
    });
  });

  test("Buy and Sell Cows Modal closes when cancel button is clicked", async () => {
    renderPage();

    expect(await screen.findByTestId("buy-cow-button")).toBeInTheDocument();

    fireEvent.click(screen.getByTestId("buy-cow-button"));

    expect(await screen.findByTestId("buy-cows-modal")).toBeInTheDocument();

    fireEvent.click(screen.getByTestId("buy-cows-modal-cancel"));

    await waitFor(() => {
      expect(screen.queryByTestId("buy-cows-modal")).not.toBeInTheDocument();
    });
  });

  test("Doesn't show chat button for non-admins if showChat is false", async () => {
    setupDefaultMocks({
      gamePlus: {
        game: {
          id: 1,
          name: "Sample Game",
          showChat: false,
          hidden: false,
        },
        totalPlayers: 5,
        totalCows: 5,
      },
      farmerResponse: {
        status: 200,
        body: {
          gameId: 1,
          id: 1,
          totalWealth: 0,
          userId: 1,
        },
      },
      gameAll: [
        {
          id: 1,
          name: "Sample Game",
          hidden: false,
        },
      ],
    });

    renderPage();

    await waitFor(() => {
      expect(
        screen.queryByTestId("playpage-chat-toggle"),
      ).not.toBeInTheDocument();
    });
  });

  test("Shows chat button for admins if showChat is false", async () => {
    setupDefaultMocks({
      currentUser: apiCurrentUserFixtures.adminUser,
      gamePlus: {
        game: {
          id: 1,
          name: "Sample Game",
          showChat: false,
          hidden: false,
        },
        totalPlayers: 5,
        totalCows: 5,
      },
      farmerResponse: {
        status: 200,
        body: {
          gameId: 1,
          id: 1,
          totalWealth: 0,
          userId: 1,
        },
      },
      gameAll: [
        {
          id: 1,
          name: "Sample Game",
          hidden: false,
        },
      ],
    });

    renderPage();

    await waitFor(() => {
      expect(screen.getByTestId("playpage-chat-toggle")).toBeInTheDocument();
    });
  });

  test("User that has not joined any game is trying to access an unjoined common", async () => {
    setupDefaultMocks({
      currentUser: {
        user: {
          id: 1,
          email: "pconrad.cis@gmail.com",
          googleSub: "102656447703889917227",
          pictureUrl:
            "https://lh3.googleusercontent.com/a-/AOh14GhpDBUt8eCEqiRT45hrFbcimsX_h1ONn0dc3HV8Bp8=s96-c",
          fullName: "Phil Conrad",
          givenName: "Phil",
          familyName: "Conrad",
          emailVerified: true,
          locale: "en",
          hostedDomain: null,
          admin: false,
          game: [],
        },
        roles: [
          {
            authority: "ROLE_USER",
          },
        ],
      },
    });

    renderPage();

    await waitFor(() => {
      expect(
        screen.getByText("You have yet to join this game!"),
      ).toBeInTheDocument();
    });

    expect(screen.queryByTestId("game-card")).not.toBeInTheDocument();
  });

  test("User that has joined one game is trying to access an unjoined common", async () => {
    setupDefaultMocks({
      currentUser: {
        user: {
          id: 1,
          email: "pconrad.cis@gmail.com",
          googleSub: "102656447703889917227",
          pictureUrl:
            "https://lh3.googleusercontent.com/a-/AOh14GhpDBUt8eCEqiRT45hrFbcimsX_h1ONn0dc3HV8Bp8=s96-c",
          fullName: "Phil Conrad",
          givenName: "Phil",
          familyName: "Conrad",
          emailVerified: true,
          locale: "en",
          hostedDomain: null,
          admin: false,
          game: [
            {
              id: 4,
              name: "Game4",
            },
          ],
        },
        roles: [
          {
            authority: "ROLE_USER",
          },
        ],
      },
    });

    renderPage();

    await waitFor(() => {
      expect(
        screen.getByText("You have yet to join this game!"),
      ).toBeInTheDocument();
    });

    expect(screen.queryByTestId("game-card")).not.toBeInTheDocument();
  });

  test("User that has joined one game is trying to access a joined common", async () => {
    setupDefaultMocks({
      currentUser: {
        user: {
          id: 1,
          email: "pconrad.cis@gmail.com",
          googleSub: "102656447703889917227",
          pictureUrl:
            "https://lh3.googleusercontent.com/a-/AOh14GhpDBUt8eCEqiRT45hrFbcimsX_h1ONn0dc3HV8Bp8=s96-c",
          fullName: "Phil Conrad",
          givenName: "Phil",
          familyName: "Conrad",
          emailVerified: true,
          locale: "en",
          hostedDomain: null,
          admin: false,
          game: [
            {
              id: 1,
              name: "Game1",
            },
          ],
        },
        roles: [
          {
            authority: "ROLE_USER",
          },
        ],
      },
    });

    renderPage();

    await waitFor(() => {
      expect(screen.getByText("Announcements")).toBeInTheDocument();
    });

    expect(
      screen.queryByText("You have yet to join this game!"),
    ).not.toBeInTheDocument();
    expect(screen.getByTestId("game-card")).toBeInTheDocument();
  });

  test("User not allowed and hasn't matched any game should have 'notallowed' true", async () => {
    setupDefaultMocks({
      currentUser: {
        user: {
          id: 1,
          email: "pconrad.cis@gmail.com",
          googleSub: "102656447703889917227",
          pictureUrl:
            "https://lh3.googleusercontent.com/a-/AOh14GhpDBUt8eCEqiRT45hrFbcimsX_h1ONn0dc3HV8Bp8=s96-c",
          fullName: "Phil Conrad",
          givenName: "Phil",
          familyName: "Conrad",
          emailVerified: true,
          locale: "en",
          hostedDomain: null,
          admin: false,
          game: [
            {
              id: 4,
              name: "Game4",
            },
          ],
        },
        roles: [
          {
            authority: "ROLE_USER",
          },
        ],
      },
    });

    renderPage();

    await waitFor(() => {
      expect(
        screen.getByText("You have yet to join this game!"),
      ).toBeInTheDocument();
    });

    expect(screen.queryByText("Announcements")).not.toBeInTheDocument();
    expect(screen.queryByTestId("game-card")).not.toBeInTheDocument();
  });

  test("User not allowed to access a game that does not exist", async () => {
    setupDefaultMocks({
      currentUser: {
        user: {
          id: 1,
          email: "pconrad.cis@gmail.com",
          googleSub: "102656447703889917227",
          pictureUrl:
            "https://lh3.googleusercontent.com/a-/AOh14GhpDBUt8eCEqiRT45hrFbcimsX_h1ONn0dc3HV8Bp8=s96-c",
          fullName: "Phil Conrad",
          givenName: "Phil",
          familyName: "Conrad",
          emailVerified: true,
          locale: "en",
          hostedDomain: null,
          admin: false,
          game: [
            {
              id: 4,
              name: "Game4",
            },
          ],
        },
        roles: [
          {
            authority: "ROLE_USER",
          },
        ],
      },
      gamePlus: undefined,
    });

    renderPage();

    await waitFor(() => {
      expect(screen.getByText("This game does not exist!")).toBeInTheDocument();
    });
  });

  test("shows current announcements when user is allowed and announcements are loaded", async () => {
    currentAnnouncements = [
      {
        id: 1,
        announcementText: "This is a current announcement.",
      },
    ];

    renderPage();

    expect(
      await screen.findByTestId("CurrentAnnouncements"),
    ).toBeInTheDocument();

    expect(
      await screen.findByText("This is a current announcement."),
    ).toBeInTheDocument();
  });

  test("does not show current announcements when user is not allowed", async () => {
    currentAnnouncements = [
      {
        id: 1,
        announcementText: "This announcement should not show.",
      },
    ];

    setupDefaultMocks({
      gamePlus: {
        game: {
          id: 999,
          name: "Different Game",
          showChat: true,
          hidden: false,
        },
        totalPlayers: 5,
        totalCows: 5,
      },
    });

    renderPage();

    expect(
      await screen.findByText("You have yet to join this game!"),
    ).toBeInTheDocument();

    expect(
      screen.queryByText("This announcement should not show."),
    ).not.toBeInTheDocument();
  });

  test("shows access denied message when a joined user is no longer enrolled in the linked course", async () => {
    setupDefaultMocks({
      currentUser: {
        user: {
          id: 1,
          email: "pconrad.cis@gmail.com",
          googleSub: "102656447703889917227",
          pictureUrl:
            "https://lh3.googleusercontent.com/a-/AOh14GhpDBUt8eCEqiRT45hrFbcimsX_h1ONn0dc3HV8Bp8=s96-c",
          fullName: "Phil Conrad",
          givenName: "Phil",
          familyName: "Conrad",
          emailVerified: true,
          locale: "en",
          hostedDomain: null,
          admin: false,
          game: [
            {
              id: 1,
              name: "Game1",
            },
          ],
        },
        roles: [
          {
            authority: "ROLE_USER",
          },
        ],
      },
      farmerResponse: {
        status: 403,
        body: {
          message: "Not enrolled in course associated with game",
          type: "NotEnrolledInCourseAssociatedWithGameException",
        },
      },
    });

    renderPage();

    expect(
      await screen.findByText(
        "You do not currently have access to this Game. Please contact your instructor if you think this is an error",
      ),
    ).toBeInTheDocument();

    expect(
      screen.queryByText("You have yet to join this game!"),
    ).not.toBeInTheDocument();
    expect(screen.queryByTestId("gamePlay-title")).not.toBeInTheDocument();
    expect(screen.queryByTestId("ManageCows")).not.toBeInTheDocument();
  });

  test("does not show access denied message for unrelated 403 errors", async () => {
    setupDefaultMocks({
      currentUser: {
        ...apiCurrentUserFixtures.userOnly,
        user: {
          ...apiCurrentUserFixtures.userOnly.user,
          game: [{ id: 1, name: "Game1" }],
        },
      },
      farmerResponse: {
        status: 403,
        body: {
          message: "Forbidden",
          type: "SomeOtherException",
        },
      },
    });

    renderPage();

    expect(await screen.findByTestId("gamePlay-title")).toBeInTheDocument();
    expect(
      screen.queryByText(
        "You do not currently have access to this Game. Please contact your instructor if you think this is an error",
      ),
    ).not.toBeInTheDocument();
  });

  test("does not show access denied message when the 403 error payload has no type", async () => {
    setupDefaultMocks({
      currentUser: {
        ...apiCurrentUserFixtures.userOnly,
        user: {
          ...apiCurrentUserFixtures.userOnly.user,
          game: [{ id: 1, name: "Game1" }],
        },
      },
      farmerResponse: {
        status: 403,
        body: {},
      },
    });

    renderPage();

    expect(await screen.findByTestId("gamePlay-title")).toBeInTheDocument();
    expect(
      screen.queryByText(
        "You do not currently have access to this Game. Please contact your instructor if you think this is an error",
      ),
    ).not.toBeInTheDocument();
  });

  test("does not show access denied message when the error type matches but the status is not 403", async () => {
    setupDefaultMocks({
      currentUser: {
        ...apiCurrentUserFixtures.userOnly,
        user: {
          ...apiCurrentUserFixtures.userOnly.user,
          game: [{ id: 1, name: "Game1" }],
        },
      },
      farmerResponse: {
        status: 404,
        body: {
          message: "Not enrolled in course associated with game",
          type: "NotEnrolledInCourseAssociatedWithGameException",
        },
      },
    });

    renderPage();

    expect(await screen.findByTestId("gamePlay-title")).toBeInTheDocument();
    expect(
      screen.queryByText(
        "You do not currently have access to this Game. Please contact your instructor if you think this is an error",
      ),
    ).not.toBeInTheDocument();
  });
});
