import React from "react";
import { Route, Routes } from "react-router";
import { http, HttpResponse } from "msw";

import MyConsentDecisionPage from "main/pages/MyConsentDecisionPage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import { consentFixtures } from "fixtures/consentFixtures";

export default {
  title: "pages/MyConsentDecisionPage",
  component: MyConsentDecisionPage,
};

const { approvedBriefing, decisionsAboutThreeGames } = consentFixtures;

const Template = ({ gameId }) => (
  <Routes location={`/profile/consent/${gameId}`}>
    <Route
      path="/profile/consent/:gameId"
      element={<MyConsentDecisionPage />}
    />
  </Routes>
);

// Saying yes is about the briefing that the game has now: the approved one.
const handlers = ({ briefing = () => HttpResponse.json(approvedBriefing) }) => [
  http.get("/api/currentUser", () =>
    HttpResponse.json(apiCurrentUserFixtures.userOnly),
  ),
  http.get("/api/systemInfo", () =>
    HttpResponse.json(systemInfoFixtures.showingNeither),
  ),
  http.get("/api/consent-decisions/mine", () =>
    HttpResponse.json(decisionsAboutThreeGames),
  ),
  http.get("/api/game/consent-briefing", briefing),
  http.post("/api/consent-decisions", async ({ request }) => {
    const decision = await request.json();
    const answered = decisionsAboutThreeGames.find(
      (earlier) => earlier.gameId === decision.gameId,
    );
    return HttpResponse.json({
      ...decision,
      id: 22,
      gameName: answered.gameName,
      consentBriefing: decision.agreed
        ? approvedBriefing
        : answered.consentBriefing,
      decidedAt: new Date().toISOString(),
    });
  }),
];

// A no, after a yes. The game now has a newer briefing to say yes to.
export const SaidNo = Template.bind({});
SaidNo.args = { gameId: 12 };
SaidNo.parameters = { msw: handlers({}) };

// A yes, which can be changed to a no
export const SaidYes = Template.bind({});
SaidYes.args = { gameId: 13 };
SaidYes.parameters = { msw: handlers({}) };

// A no about a game that was deleted, so it can't change to a yes
export const DeletedGame = Template.bind({});
DeletedGame.args = { gameId: 14 };
DeletedGame.parameters = { msw: handlers({}) };

// A no about a game that is hidden now: "Change to yes" says why not.
export const HiddenGame = Template.bind({});
HiddenGame.args = { gameId: 12 };
HiddenGame.parameters = {
  msw: handlers({
    briefing: () =>
      HttpResponse.json(
        { type: "GameHiddenException", message: "Game 12 is hidden" },
        { status: 400 },
      ),
  }),
};

// A game that the player was never asked about
export const NotAsked = Template.bind({});
NotAsked.args = { gameId: 15 };
NotAsked.parameters = { msw: handlers({}) };
