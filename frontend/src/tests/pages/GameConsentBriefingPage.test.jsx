import fs from "node:fs";
import path from "node:path";
import process from "node:process";
import {
  fireEvent,
  render,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter, Route, Routes } from "react-router";
import { toast } from "react-toastify";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import GameConsentBriefingPage from "main/pages/GameConsentBriefingPage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import { consentFixtures } from "fixtures/consentFixtures";
import { vi } from "vitest";

describe("GameConsentBriefingPage", () => {
  const axiosMock = new AxiosMockAdapter(axios);
  const { betaBriefing, approvedBriefing, game, decisions } = consentFixtures;
  let queryClient;

  beforeEach(() => {
    axiosMock.reset();
    queryClient = new QueryClient({
      defaultOptions: { queries: { retry: false } },
    });
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.userOnly);
    axiosMock
      .onGet("/api/systemInfo")
      .reply(200, systemInfoFixtures.showingNeither);
    axiosMock
      .onGet("/api/game/consent-briefing", { params: { gameId: "12" } })
      .reply(200, betaBriefing);
    axiosMock.onGet("/api/game", { params: { id: "12" } }).reply(200, game);
    axiosMock.onGet("/api/consent-decisions/mine").reply(200, []);
    axiosMock.onPost("/api/consent-decisions").reply((request) => [
      200,
      {
        ...JSON.parse(request.data),
        id: 22,
        gameName: "Chem Cows",
        consentBriefing: betaBriefing,
        decidedAt: "2026-12-20T18:00:00Z",
      },
    ]);
    axiosMock.onPost("/api/game/join").reply(200, game);
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  const renderPage = () =>
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={["/game/12/consent-briefing"]}>
          <Routes>
            <Route
              path="/game/:gameId/consent-briefing"
              element={<GameConsentBriefingPage />}
            />
            <Route path="/play/:gameId" element={<p>The play page</p>} />
            <Route path="/" element={<p>The home page</p>} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>,
    );

  const yes = () =>
    screen.getByLabelText("Yes, my data may be used for research.");
  const no = () =>
    screen.getByLabelText("No, my data may not be used for research.");
  const fullName = () =>
    screen.getByLabelText("Your full name, as your signature");
  const submit = () =>
    fireEvent.click(screen.getByRole("button", { name: "Submit" }));

  const openForm = async () => {
    await screen.findByLabelText("Yes, my data may be used for research.");
  };

  const answer = async (choice, name = "Pat Player") => {
    await openForm();
    fireEvent.click(choice());
    fireEvent.change(fullName(), { target: { value: name } });
    submit();
  };

  const posts = (url) =>
    axiosMock.history.post.filter((request) => request.url === url);

  // The files that players and the Human Subjects Committee download must have
  // the words of this page (see issue #511). The backend writes them, and has a
  // test like this one too, because CI runs only the tests of the side that changed.
  test("has the same words as the file of the briefing", async () => {
    // Stryker runs the tests in a copy of the frontend folder, deeper down
    let project = process.cwd();
    while (!fs.existsSync(path.join(project, "pom.xml"))) {
      project = path.dirname(project);
    }
    const words = JSON.parse(
      fs.readFileSync(
        path.join(project, "src/main/resources/consent-form-words.json"),
        "utf8",
      ),
    );
    axiosMock
      .onGet("/api/game/consent-briefing", { params: { gameId: "12" } })
      .reply(200, approvedBriefing);
    const { container, unmount } = renderPage();
    await openForm();

    expect(
      screen.getAllByRole("heading", { level: 3 }).map((h) => h.textContent),
    ).toEqual(words.sections);
    expect(container).toHaveTextContent(
      `${words.protocolReference} ${approvedBriefing.protocolReference}`,
    );
    expect(screen.getAllByText(words.notApplicable)).toHaveLength(2);
    expect(
      screen.getByRole("group", { name: words.question }),
    ).toBeInTheDocument();
    expect(screen.getByLabelText(words.yes)).toBeInTheDocument();
    expect(screen.getByLabelText(words.no)).toBeInTheDocument();
    expect(screen.getByLabelText(words.signature)).toBeInTheDocument();
    expect(container).toHaveTextContent(words.eitherWay);
    unmount();

    axiosMock
      .onGet("/api/game/consent-briefing", { params: { gameId: "12" } })
      .reply(200, { ...betaBriefing, content: {} });
    queryClient.clear();
    renderPage();
    expect(
      await screen.findByTestId("ConsentBriefingView-beta-notice"),
    ).toHaveTextContent(new RegExp(`^${words.betaNotice}$`));
    expect(screen.getAllByText(words.noInformation)).toHaveLength(9);
  });

  test("offers a copy of the briefing to download", async () => {
    renderPage();
    fireEvent.click(await screen.findByRole("button", { name: "Download" }));

    expect(screen.getByText("PDF (.pdf)")).toHaveAttribute(
      "href",
      "/api/consent-decisions/briefing-file?gameId=12&consentBriefingId=8&format=PDF",
    );
  });

  test("shows the game, its briefing, and a question with no answer chosen", async () => {
    renderPage();
    await openForm();

    expect(
      screen.getByRole("heading", { name: "Research consent: Chem Cows" }),
    ).toBeInTheDocument();
    expect(screen.getByText("HappyCows research study")).toBeInTheDocument();
    expect(
      screen.getByTestId("ConsentBriefingView-beta-notice"),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("group", {
        name: "May the data from your play in this game be used for research?",
      }),
    ).toBeInTheDocument();
    expect(yes()).not.toBeChecked();
    expect(no()).not.toBeChecked();
    expect(fullName()).toHaveValue("");
    expect(
      screen.getByText(
        "Either way, you join the game, and nothing in it is different. You can change your decision at any time on your profile page: click your email address in the upper right corner (on a phone or a small screen, it is in the menu, ☰).",
      ),
    ).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Cancel" })).toBeInTheDocument();
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  test("keeps the briefing and the game where they can be loaded again", async () => {
    renderPage();
    await openForm();

    expect(
      queryClient.getQueryData(["/api/game/consent-briefing?gameId=12"]),
    ).toEqual(betaBriefing);
    expect(queryClient.getQueryData(["/api/game?id=12"])).toEqual(game);
  });

  test("asks for nothing until the briefing and the player's decisions have loaded", async () => {
    axiosMock
      .onGet("/api/consent-decisions/mine")
      .reply(() => new Promise(() => {}));
    renderPage();

    expect(
      await screen.findByText("HappyCows research study"),
    ).toBeInTheDocument();
    expect(
      screen.queryByTestId("GameConsentBriefingPage-decision"),
    ).not.toBeInTheDocument();
    expect(
      screen.getByRole("heading", { name: "Research consent: Chem Cows" }),
    ).toBeInTheDocument();
  });

  test("shows the heading without the name until the game has loaded", async () => {
    axiosMock
      .onGet("/api/game", { params: { id: "12" } })
      .reply(() => new Promise(() => {}));
    renderPage();
    await openForm();

    expect(
      screen.getByRole("heading", { name: "Research consent" }),
    ).toBeInTheDocument();
  });

  test("cannot be submitted without an answer and a name", async () => {
    renderPage();
    await openForm();

    submit();

    expect(await screen.findByText("Choose yes or no.")).toBeInTheDocument();
    expect(
      screen.getByText("Type your full name to sign."),
    ).toBeInTheDocument();
    expect(yes()).toHaveClass("is-invalid");
    expect(no()).toHaveClass("is-invalid");
    expect(fullName()).toHaveClass("is-invalid");
    expect(posts("/api/consent-decisions")).toHaveLength(0);
  });

  test("a name of only spaces is not a signature", async () => {
    renderPage();

    await answer(yes, "   ");

    expect(
      await screen.findByText("Type your full name to sign."),
    ).toBeInTheDocument();
    expect(screen.queryByText("Choose yes or no.")).not.toBeInTheDocument();
    expect(yes()).not.toHaveClass("is-invalid");
    expect(posts("/api/consent-decisions")).toHaveLength(0);
  });

  test("a name can have at most 255 characters", async () => {
    renderPage();

    await answer(no, "P".repeat(256));

    expect(
      await screen.findByText(
        "Your full name can have at most 255 characters.",
      ),
    ).toBeInTheDocument();
    expect(posts("/api/consent-decisions")).toHaveLength(0);
  });

  test.each([
    ["yes", yes, true],
    ["no", no, false],
  ])(
    "after %s, records the decision, joins the game and opens it",
    async (_, choice, agreed) => {
      renderPage();

      await answer(choice, "P".repeat(255));

      expect(await screen.findByText("The play page")).toBeInTheDocument();
      expect(JSON.parse(posts("/api/consent-decisions")[0].data)).toEqual({
        gameId: 12,
        consentBriefingId: 8,
        agreed,
        fullName: "P".repeat(255),
      });
      expect(posts("/api/game/join")[0].params).toEqual({ gameId: "12" });
      // the play page sees the decision at once
      expect(
        queryClient.getQueryData(["/api/consent-decisions/mine"]),
      ).toMatchObject([{ id: 22, agreed }]);
    },
  );

  test("forgets the copy of the game that the play page had, which may name an older briefing", async () => {
    queryClient.setQueryData(["/api/game/plus?id=12"], {
      game: { ...game, consentBriefingId: 7 },
    });
    renderPage();

    await answer(yes);

    expect(await screen.findByText("The play page")).toBeInTheDocument();
    expect(queryClient.getQueryData(["/api/game/plus?id=12"])).toBeUndefined();
  });

  test("opens the game only after the player is known to be in it", async () => {
    const invalidate = vi.spyOn(queryClient, "invalidateQueries");
    renderPage();

    await answer(yes);

    expect(await screen.findByText("The play page")).toBeInTheDocument();
    expect(invalidate).toHaveBeenCalledWith("/api/currentUser");
  });

  test("cancel records nothing and does not join", async () => {
    renderPage();
    await openForm();
    fireEvent.click(yes());

    fireEvent.click(screen.getByRole("button", { name: "Cancel" }));

    expect(await screen.findByText("The home page")).toBeInTheDocument();
    expect(axiosMock.history.post).toHaveLength(0);
  });

  test("when the briefing was replaced meanwhile, says so, shows the new one and asks again", async () => {
    const message =
      'The consent briefing for game "Chem Cows" was replaced while you were reading it. Please read the new one, and decide again.';
    axiosMock
      .onPost("/api/consent-decisions")
      .reply(409, { type: "ConsentBriefingChangedException", message });
    const toastError = vi.spyOn(toast, "error");
    renderPage();
    await answer(yes);
    axiosMock
      .onGet("/api/game/consent-briefing", { params: { gameId: "12" } })
      .reply(200, approvedBriefing);

    expect(
      await screen.findByTestId("GameConsentBriefingPage-changed"),
    ).toHaveTextContent(message);
    expect(
      await screen.findByText("HappyCows research study, approved"),
    ).toBeInTheDocument();
    expect(yes()).not.toBeChecked();
    expect(fullName()).toHaveValue("Pat Player");
    expect(posts("/api/game/join")).toHaveLength(0);
    expect(toastError).not.toHaveBeenCalled();

    // the next answer is about the new briefing, and the message goes away
    axiosMock.onPost("/api/consent-decisions").reply(200, {
      id: 23,
      gameId: 12,
      consentBriefing: approvedBriefing,
      agreed: true,
    });
    fireEvent.click(yes());
    submit();
    expect(await screen.findByText("The play page")).toBeInTheDocument();
    expect(
      JSON.parse(posts("/api/consent-decisions")[1].data).consentBriefingId,
    ).toBe(9);
  });

  test("hides the message about a replaced briefing when the player answers again", async () => {
    let answers = 0;
    axiosMock.onPost("/api/consent-decisions").reply(() => {
      answers += 1;
      // the second answer never gets a reply
      return answers === 1
        ? [409, { message: "Replaced" }]
        : new Promise(() => {});
    });
    renderPage();
    await answer(no);
    expect(await screen.findByText("Replaced")).toBeInTheDocument();

    fireEvent.click(no());
    submit();

    await waitFor(() =>
      expect(screen.queryByText("Replaced")).not.toBeInTheDocument(),
    );
  });

  test.each([
    [{ message: "Game with id 12 is hidden" }, "Game with id 12 is hidden"],
    [undefined, "Your decision could not be saved."],
  ])(
    "shows other reasons for refusing a decision, and stays",
    async (data, shown) => {
      axiosMock.onPost("/api/consent-decisions").reply(400, data);
      const toastError = vi.spyOn(toast, "error");
      renderPage();

      await answer(yes);

      await waitFor(() => expect(toastError).toHaveBeenCalledWith(shown));
      expect(posts("/api/game/join")).toHaveLength(0);
      expect(
        screen.queryByTestId("GameConsentBriefingPage-changed"),
      ).not.toBeInTheDocument();
      expect(yes()).toBeChecked();
    },
  );

  test("a player who has answered this briefing sees their answer, and can go to the game", async () => {
    axiosMock.onGet("/api/consent-decisions/mine").reply(200, decisions);
    renderPage();

    const decision = await screen.findByTestId(
      "GameConsentBriefingPage-decision",
    );
    expect(decision).toHaveTextContent(
      `You answered no on ${new Date("2026-12-05T18:00:00Z").toLocaleDateString()}. You can change your decision at any time on your profile page: click your email address in the upper right corner (on a phone or a small screen, it is in the menu, ☰).`,
    );
    expect(within(decision).queryByRole("group")).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Go to the game" }));
    expect(await screen.findByText("The play page")).toBeInTheDocument();
    expect(posts("/api/consent-decisions")).toHaveLength(0);
    expect(posts("/api/game/join")).toHaveLength(1);
  });

  test("shows a yes as yes", async () => {
    axiosMock.onGet("/api/consent-decisions/mine").reply(200, [decisions[1]]);
    renderPage();

    expect(
      await screen.findByTestId("GameConsentBriefingPage-decision"),
    ).toHaveTextContent(/^You answered yes on /);
  });

  test("a player who has answered can go back to the games", async () => {
    axiosMock.onGet("/api/consent-decisions/mine").reply(200, decisions);
    renderPage();

    fireEvent.click(
      await screen.findByRole("button", { name: "Back to games" }),
    );

    expect(await screen.findByText("The home page")).toBeInTheDocument();
  });

  test("an answer to an earlier briefing does not count", async () => {
    axiosMock
      .onGet("/api/game/consent-briefing", { params: { gameId: "12" } })
      .reply(200, approvedBriefing);
    axiosMock.onGet("/api/consent-decisions/mine").reply(200, decisions);
    renderPage();

    await openForm();
    expect(screen.queryByText(/^You answered/)).not.toBeInTheDocument();
  });
});
