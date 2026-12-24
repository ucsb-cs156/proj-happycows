import {
  cleanup,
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
import { vi } from "vitest";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { gameBriefingsFixtures } from "fixtures/gameBriefingsFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import AdminGameConsentBriefingsPage from "main/pages/AdminGameConsentBriefingsPage";
import { formatDateTime } from "main/utils/dateUtils";

describe("AdminGameConsentBriefingsPage", () => {
  const axiosMock = new AxiosMockAdapter(axios);
  const URL = "/api/game/consent-briefings";
  const { asking, detachable, onlyOne, stopped, none } = gameBriefingsFixtures;

  // What the backend has for this game from now on
  const reply = (briefings) =>
    axiosMock.onGet(URL, { params: { gameId: "12" } }).reply(200, briefings);

  beforeEach(() => {
    axiosMock.reset();
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.instructorUser);
    axiosMock
      .onGet("/api/systemInfo")
      .reply(200, systemInfoFixtures.showingNeither);
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  const show = async (briefings, view = "admin") => {
    reply(briefings);
    render(
      <QueryClientProvider
        client={
          new QueryClient({ defaultOptions: { queries: { retry: false } } })
        }
      >
        <MemoryRouter initialEntries={[`/${view}/game-consent-briefings/12`]}>
          <Routes>
            <Route
              path="/:view/game-consent-briefings/:gameId"
              element={<AdminGameConsentBriefingsPage />}
            />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>,
    );
    expect(
      screen.getByRole("heading", { name: "Consent briefings" }),
    ).toBeInTheDocument();
    await screen.findByRole("heading", {
      name: "Consent briefings: Chem Cows",
    });
  };

  const card = (id) => within(screen.getByTestId(`BriefingOfGame-${id}`));
  const cards = () =>
    screen
      .queryAllByTestId(/^BriefingOfGame-/)
      .map((element) => element.getAttribute("data-testid"));
  const button = (name) => screen.getByRole("button", { name });
  const requests = (method) =>
    axiosMock.history[method].map(({ url, params }) => ({ url, params }));
  const loads = () =>
    axiosMock.history.get.filter(({ url }) => url === URL).length;
  const loadsOfUser = () =>
    axiosMock.history.get.filter(({ url }) => url === "/api/currentUser")
      .length;

  test("lists the briefings, and who has decided and who hasn't, but not what they decided", async () => {
    await show(asking);

    expect(
      screen.getByText(
        "Here you can see which players have decided about a briefing, but not what they decided.",
      ),
    ).toBeInTheDocument();
    expect(cards()).toEqual(["BriefingOfGame-9", "BriefingOfGame-8"]);
    const active = card(9);
    expect(
      active.getByRole("link", { name: "HappyCows research study" }),
    ).toHaveAttribute("href", "/admin/consent-briefings/9");
    expect(active.getByText("Active")).toHaveClass("bg-success");
    expect(active.getByRole("heading").textContent).toBe(
      "HappyCows research study Active",
    );
    expect(
      active.getByText(
        `ID: 9 · Approved (Protocol 2026-123) · Attached: ${formatDateTime("2026-12-02T18:00:00Z")}`,
      ),
    ).toBeInTheDocument();
    const [decided, notDecided] = active.getAllByRole("group");
    expect(decided).toHaveTextContent(
      /^3 players have decided about itBo BisonCy CoyoteCy Coyote$/,
    );
    expect(notDecided).toHaveTextContent(
      /^1 player hasn't decided about it yetAnn Antelope$/,
    );

    const earlier = card(8);
    expect(earlier.getByText("Not active")).toHaveClass("bg-secondary");
    expect(earlier.getByText(/^ID: 8 · Beta testing · /)).toBeInTheDocument();
    expect(earlier.getAllByRole("group")).toHaveLength(1);
    expect(earlier.getByRole("group")).toHaveTextContent(
      /^1 player has decided about itAnn Antelope$/,
    );
    expect(
      screen.getAllByText(
        "It stays with this game, because players have already decided about it.",
      ),
    ).toHaveLength(2);
    expect(
      screen.queryByRole("button", { name: "Detach" }),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByRole("link", { name: "edit the game" }),
    ).not.toBeInTheDocument();
  });

  test("a list without names can't be opened", async () => {
    await show(onlyOne);

    expect(
      card(9).getByText("0 players have decided about it"),
    ).toBeInTheDocument();
    expect(
      card(9).getByText("0 players haven't decided about it yet"),
    ).toBeInTheDocument();
    expect(card(9).queryByRole("group")).not.toBeInTheDocument();
  });

  test("says how a game gets its first briefing", async () => {
    await show(none);

    expect(
      screen.getByText(/^This game has no consent briefing\. To choose one,/)
        .textContent,
    ).toBe("This game has no consent briefing. To choose one, edit the game.");
    expect(screen.getByRole("link", { name: "edit the game" })).toHaveAttribute(
      "href",
      "/admin/editgame/12",
    );
    expect(cards()).toEqual([]);
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  test("in the instructor view, the links stay in that view", async () => {
    await show(asking, "instructor");
    expect(
      card(9).getByRole("link", { name: "HappyCows research study" }),
    ).toHaveAttribute("href", "/instructor/consent-briefings/9");
    cleanup();

    await show(none, "instructor");
    expect(screen.getByRole("link", { name: "edit the game" })).toHaveAttribute(
      "href",
      "/instructor/editgame/12",
    );
  });

  test("a game can stop asking, and ask again", async () => {
    await show(asking);
    axiosMock.onPut(`${URL}/stop`).reply(200, {});
    axiosMock.onPut(`${URL}/ask`).reply(200, {});
    expect(screen.getByRole("alert")).toHaveClass("alert-info");
    expect(screen.getByRole("alert")).toHaveTextContent(
      /^Players have to say yes or no to “HappyCows research study” before they can play\. If you stop asking, they can play without deciding, and you can ask again later\.Stop asking$/,
    );
    const loadsOfUserBefore = loadsOfUser();

    reply(stopped);
    fireEvent.click(button("Stop asking"));

    const askAgain = await screen.findByRole("button", { name: "Ask again" });
    expect(requests("put")).toEqual([
      { url: `${URL}/stop`, params: { gameId: "12" } },
    ]);
    expect(screen.getByRole("alert")).toHaveClass("alert-warning");
    expect(screen.getByRole("alert")).toHaveTextContent(
      /^This game has stopped asking, so it has no active briefing\. If you ask again, players have to say yes or no to “HappyCows research study” before they can play, except those who have already done so\.Ask again$/,
    );
    expect(card(9).getByText("Not active")).toBeInTheDocument();
    expect(
      card(9).queryByText(/haven't decided about it yet/),
    ).not.toBeInTheDocument();
    // only this game's briefings are loaded again
    expect(loadsOfUser()).toBe(loadsOfUserBefore);

    reply(asking);
    await waitFor(() => expect(askAgain).toBeEnabled());
    fireEvent.click(askAgain);

    await screen.findByRole("button", { name: "Stop asking" });
    expect(requests("put")[1]).toEqual({
      url: `${URL}/ask`,
      params: { gameId: "12" },
    });
  });

  test("a briefing that nobody has decided about can be detached, after confirming it", async () => {
    const confirm = vi.spyOn(window, "confirm").mockReturnValue(false);
    await show(detachable);
    axiosMock.onDelete(URL).reply(200, {});
    const loadsBefore = loads();

    fireEvent.click(button("Detach"));

    expect(confirm).toHaveBeenCalledWith(
      'Detach "HappyCows research study" from this game? The game will ask about "HappyCows trial" again. You can then edit it, delete it, or use it in a game again.',
    );
    expect(requests("delete")).toEqual([]);

    confirm.mockReturnValue(true);
    reply(none);
    fireEvent.click(button("Detach"));

    await waitFor(() => expect(cards()).toEqual([]));
    expect(requests("delete")).toEqual([
      { url: URL, params: { gameId: "12", briefingId: 9 } },
    ]);
    expect(loads()).toBe(loadsBefore + 1);
  });

  test.each([
    [
      "the only one",
      onlyOne,
      'Detach "HappyCows research study" from this game? The game will have no consent briefing, so players won\'t be asked. You can then edit it, delete it, or use it in a game again.',
    ],
    [
      "not active",
      stopped,
      'Detach "HappyCows research study" from this game? You can then edit it, delete it, or use it in a game again.',
    ],
  ])(
    "says what happens when the briefing is %s",
    async (_name, briefings, message) => {
      const confirm = vi.spyOn(window, "confirm").mockReturnValue(false);
      await show(briefings);

      fireEvent.click(button("Detach"));

      expect(confirm).toHaveBeenCalledWith(message);
    },
  );

  test.each([
    ["Stop asking", detachable, "onPut"],
    ["Ask again", stopped, "onPut"],
    ["Detach", detachable, "onDelete"],
  ])(
    "nothing else can be clicked while %s is being saved",
    async (name, briefings, method) => {
      vi.spyOn(window, "confirm").mockReturnValue(true);
      await show(briefings);
      axiosMock[method]().reply(() => new Promise(() => {}));
      const others = screen
        .getAllByRole("button")
        .filter(({ textContent }) =>
          ["Stop asking", "Ask again", "Detach"].includes(textContent),
        );
      expect(others).toHaveLength(2);
      others.forEach((other) => expect(other).toBeEnabled());

      fireEvent.click(button(name));

      await waitFor(() =>
        others.forEach((other) => expect(other).toBeDisabled()),
      );
    },
  );
});
