import {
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
import MyConsentDecisionPage from "main/pages/MyConsentDecisionPage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import { consentFixtures } from "fixtures/consentFixtures";
import { vi } from "vitest";

describe("MyConsentDecisionPage", () => {
  const axiosMock = new AxiosMockAdapter(axios);
  const { betaBriefing, approvedBriefing, decisionsAboutThreeGames } =
    consentFixtures;
  let queryClient;

  beforeEach(() => {
    axiosMock.reset();
    // with retries, as in the app
    queryClient = new QueryClient();
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.userOnly);
    axiosMock
      .onGet("/api/systemInfo")
      .reply(200, systemInfoFixtures.showingNeither);
    axiosMock
      .onGet("/api/consent-decisions/mine")
      .reply(200, decisionsAboutThreeGames);
    axiosMock.onPost("/api/consent-decisions").reply((request) => [
      200,
      {
        ...JSON.parse(request.data),
        id: 22,
        gameName: "Some game",
        consentBriefing: approvedBriefing,
        fullName: "Pat Player",
        decidedAt: "2026-12-20T18:00:00Z",
      },
    ]);
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  const renderPage = (gameId) =>
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={[`/profile/consent/${gameId}`]}>
          <Routes>
            <Route
              path="/profile/consent/:gameId"
              element={<MyConsentDecisionPage />}
            />
            <Route path="/profile" element={<p>The profile page</p>} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>,
    );

  const dateAndTime = (instant) => new Date(instant).toLocaleString();
  const decision = () => screen.getByTestId("MyConsentDecisionPage-decision");
  const button = (name) => screen.getByRole("button", { name });
  const fullName = () =>
    screen.getByLabelText("Your full name, as your signature");
  const sign = (name) =>
    fireEvent.change(fullName(), { target: { value: name } });
  const posted = () => JSON.parse(axiosMock.history.post[0].data);

  test("shows the decision, the briefing that was answered, and the earlier decisions", async () => {
    renderPage(12);

    expect(
      await screen.findByRole("heading", {
        name: "Research consent: Chem Cows",
      }),
    ).toBeInTheDocument();
    expect(decision()).toHaveTextContent(
      `Your decision: No, your data may not be used for research.Signed "Pat Player" on ${dateAndTime("2026-12-05T18:00:00Z")}`,
    );
    expect(
      screen.getByRole("heading", { name: "The briefing that you answered" }),
    ).toBeInTheDocument();
    // the briefing is the beta test one
    expect(
      screen.getByTestId("ConsentBriefingView-beta-notice"),
    ).toBeInTheDocument();
    const rows = screen.getAllByRole("row");
    expect(rows.map((row) => row.textContent)).toEqual([
      "DateDecisionBriefingSignature",
      `${dateAndTime("2026-12-01T18:00:00Z")}YesHappyCows research studyPat Player`,
    ]);
    expect(
      screen.getByRole("link", { name: "Back to your profile" }),
    ).toHaveAttribute("href", "/profile");
    expect(button("Change to yes")).toBeInTheDocument();
    expect(screen.queryByText(/saved/)).not.toBeInTheDocument();
  });

  test("offers a copy of the briefing that was answered to download", async () => {
    renderPage(12);
    fireEvent.click(await screen.findByRole("button", { name: "Download" }));

    expect(screen.getByText("Word (.docx)")).toHaveAttribute(
      "href",
      `/api/consent-decisions/briefing-file?gameId=12&consentBriefingId=${decisionsAboutThreeGames[0].consentBriefing.id}&format=DOCX`,
    );
  });

  test("lists no earlier decisions when there are none", async () => {
    renderPage(13);

    expect(
      await screen.findByRole("heading", {
        name: "Research consent: Bio Cows",
      }),
    ).toBeInTheDocument();
    expect(decision()).toHaveTextContent(
      "Your decision: Yes, your data may be used for research.",
    );
    expect(
      screen.getByText("HappyCows research study, approved"),
    ).toBeInTheDocument();
    expect(screen.queryByRole("table")).not.toBeInTheDocument();
    expect(button("Change to no")).toBeInTheDocument();
  });

  test("says so for a game that the player was not asked about", async () => {
    renderPage(15);

    expect(
      await screen.findByText("You were not asked about this game."),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("heading", { name: "Research consent" }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("link", { name: "Back to your profile" }),
    ).toHaveAttribute("href", "/profile");
  });

  test("prints the page", async () => {
    const print = vi.spyOn(window, "print").mockImplementation(() => {});
    renderPage(12);

    fireEvent.click(
      await screen.findByRole("button", { name: "Print or save" }),
    );

    expect(print).toHaveBeenCalledTimes(1);
  });

  describe("changing a yes to a no", () => {
    const openForm = async () => {
      renderPage(13);
      fireEvent.click(
        await screen.findByRole("button", { name: "Change to no" }),
      );
      return screen.getByTestId("MyConsentDecisionPage-change-to-no");
    };

    test("explains what happens to the data, and asks for a signature", async () => {
      const form = await openForm();

      expect(
        within(form).getByRole("heading", {
          name: "Change your decision to no",
        }),
      ).toBeInTheDocument();
      expect(form).toHaveTextContent(
        "If you change from yes to no, your data is left out of every later copy of the data, and researchers who have an older copy are asked to delete it. Results that were already published cannot be changed.",
      );
      expect(
        screen.queryByRole("button", { name: "Print or save" }),
      ).not.toBeInTheDocument();
      // the briefing that they said yes to is still shown
      expect(
        screen.getByText("HappyCows research study, approved"),
      ).toBeInTheDocument();

      fireEvent.click(button("Change my decision to no"));

      expect(
        await screen.findByText("Type your full name to sign."),
      ).toBeInTheDocument();
      expect(axiosMock.history.post).toHaveLength(0);
    });

    test("saves the no, and shows it with the earlier yes", async () => {
      await openForm();
      sign("Pat Player");
      fireEvent.click(button("Change my decision to no"));

      expect(
        await screen.findByText("Your new decision is saved."),
      ).toBeInTheDocument();
      expect(posted()).toEqual({
        gameId: 13,
        consentBriefingId: 9,
        agreed: false,
        fullName: "Pat Player",
      });
      expect(decision()).toHaveTextContent(
        "Your decision: No, your data may not be used for research.",
      );
      expect(
        screen.queryByTestId("MyConsentDecisionPage-change-to-no"),
      ).not.toBeInTheDocument();
      const rows = screen.getAllByRole("row");
      expect(rows[1]).toHaveTextContent(
        `${dateAndTime("2026-12-03T18:00:00Z")}Yes`,
      );
      // Starting another change hides the message
      fireEvent.click(button("Change to yes"));
      expect(
        screen.queryByText("Your new decision is saved."),
      ).not.toBeInTheDocument();
    });

    test("can be cancelled", async () => {
      await openForm();

      fireEvent.click(button("Cancel"));

      expect(
        screen.queryByTestId("MyConsentDecisionPage-change-to-no"),
      ).not.toBeInTheDocument();
      expect(button("Change to no")).toBeInTheDocument();
    });

    test("shows why the decision was not saved", async () => {
      const replies = [[400, { message: "Choose yes or no." }], [500]];
      axiosMock.onPost("/api/consent-decisions").reply(() => replies.shift());
      await openForm();
      sign("Pat Player");

      fireEvent.click(button("Change my decision to no"));
      expect(
        await screen.findByTestId("MyConsentDecisionPage-error"),
      ).toHaveTextContent("Choose yes or no.");

      fireEvent.click(button("Change my decision to no"));
      await waitFor(() =>
        expect(
          screen.getByTestId("MyConsentDecisionPage-error"),
        ).toHaveTextContent("Your decision could not be saved."),
      );
      expect(decision()).toHaveTextContent("Your decision: Yes");
    });
  });

  describe("changing a no to a yes", () => {
    const openForm = async (gameId = 12) => {
      renderPage(gameId);
      fireEvent.click(
        await screen.findByRole("button", { name: "Change to yes" }),
      );
      return screen.findByTestId("MyConsentDecisionPage-change-to-yes");
    };

    test("shows the same briefing, and saves the yes", async () => {
      axiosMock
        .onGet("/api/game/consent-briefing", { params: { gameId: "12" } })
        .reply(200, betaBriefing);
      const form = await openForm();

      expect(
        within(form).getByRole("heading", {
          name: "The briefing for this game now",
        }),
      ).toBeInTheDocument();
      expect(
        await within(form).findByText(
          "It is the same briefing that you said no to.",
        ),
      ).toBeInTheDocument();
      // shared with the page that asks before joining
      expect(
        queryClient.getQueryData(["/api/game/consent-briefing?gameId=12"]),
      ).toEqual(betaBriefing);
      // only this briefing is shown, not also the one that was answered
      expect(screen.getAllByTestId("ConsentBriefingView")).toHaveLength(1);
      expect(
        screen.queryByRole("heading", {
          name: "The briefing that you answered",
        }),
      ).not.toBeInTheDocument();

      fireEvent.click(button("Change my decision to yes"));
      expect(
        await screen.findByText("Type your full name to sign."),
      ).toBeInTheDocument();

      sign("Pat Player");
      fireEvent.click(button("Change my decision to yes"));

      expect(
        await screen.findByText("Your new decision is saved."),
      ).toBeInTheDocument();
      expect(posted()).toEqual({
        gameId: 12,
        consentBriefingId: 8,
        agreed: true,
        fullName: "Pat Player",
      });
      expect(decision()).toHaveTextContent(
        "Your decision: Yes, your data may be used for research.",
      );
      expect(
        screen.getByRole("heading", { name: "The briefing that you answered" }),
      ).toBeInTheDocument();
      expect(screen.getAllByRole("row").map((row) => row.textContent)).toEqual([
        "DateDecisionBriefingSignature",
        `${dateAndTime("2026-12-05T18:00:00Z")}NoHappyCows research studyPat Player`,
        `${dateAndTime("2026-12-01T18:00:00Z")}YesHappyCows research studyPat Player`,
      ]);
    });

    test("shows a newer briefing", async () => {
      axiosMock
        .onGet("/api/game/consent-briefing")
        .reply(200, approvedBriefing);
      const form = await openForm();

      expect(
        await within(form).findByText(
          "It is not the briefing that you said no to. Read it before you decide.",
        ),
      ).toBeInTheDocument();
      expect(
        within(form).getByText("HappyCows research study, approved"),
      ).toBeInTheDocument();
      fireEvent.click(within(form).getByRole("button", { name: "Download" }));
      expect(within(form).getByText("PDF (.pdf)")).toHaveAttribute(
        "href",
        "/api/consent-decisions/briefing-file?gameId=12&consentBriefingId=9&format=PDF",
      );
    });

    test("says why not, when the game does not ask now", async () => {
      axiosMock.onGet("/api/game/consent-briefing").reply(404, {
        message: "Consent briefing for game with id 12 not found",
      });
      await openForm();

      expect(
        await screen.findByText(
          /You can't change to yes for this game now\. You can say yes only while the game asks for a research decision, and while you may still join it\./,
        ),
      ).toBeInTheDocument();
      expect(axiosMock.history.get.filter(isBriefingRequest)).toHaveLength(1);

      fireEvent.click(button("Back"));

      expect(button("Change to yes")).toBeInTheDocument();
    });

    test("shows the new briefing, if it was replaced while the player read", async () => {
      let briefingRequests = 0;
      axiosMock.onGet("/api/game/consent-briefing").reply(() => {
        briefingRequests += 1;
        return [200, briefingRequests === 1 ? betaBriefing : approvedBriefing];
      });
      const changed =
        'The consent briefing for game "Chem Cows" was replaced while you were reading it. Please read the new one, and decide again.';
      axiosMock
        .onPost("/api/consent-decisions")
        .reply(409, { message: changed });
      const form = await openForm();
      await within(form).findByText(
        "It is the same briefing that you said no to.",
      );
      sign("Pat Player");

      fireEvent.click(button("Change my decision to yes"));

      expect(
        await within(form).findByText("HappyCows research study, approved"),
      ).toBeInTheDocument();
      expect(
        screen.getByTestId("MyConsentDecisionPage-error"),
      ).toHaveTextContent(changed);
      expect(decision()).toHaveTextContent("Your decision: No");
    });

    test("is not offered for a game that was deleted", async () => {
      renderPage(14);

      expect(
        await screen.findByRole("heading", {
          name: "Research consent: A deleted game (id 14)",
        }),
      ).toBeInTheDocument();
      expect(
        screen.getByText("The game was deleted, so you can't change to yes."),
      ).toBeInTheDocument();
      expect(
        screen.queryByRole("button", { name: "Change to yes" }),
      ).not.toBeInTheDocument();
    });
  });

  const isBriefingRequest = (request) =>
    request.url === "/api/game/consent-briefing";
});
