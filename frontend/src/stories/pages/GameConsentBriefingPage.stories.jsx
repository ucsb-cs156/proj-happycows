import React from "react";
import { Route, Routes } from "react-router";
import { http, HttpResponse } from "msw";

import GameConsentBriefingPage from "main/pages/GameConsentBriefingPage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import { consentFixtures } from "fixtures/consentFixtures";

export default {
  title: "pages/GameConsentBriefingPage",
  component: GameConsentBriefingPage,
};

const Template = () => (
  <Routes location="/game/12/consent-briefing">
    <Route
      path="/game/:gameId/consent-briefing"
      element={<GameConsentBriefingPage />}
    />
  </Routes>
);

const handlers = ({ briefing, decisions = [], decide }) => [
  http.get("/api/currentUser", () =>
    HttpResponse.json(apiCurrentUserFixtures.userOnly),
  ),
  http.get("/api/systemInfo", () =>
    HttpResponse.json(systemInfoFixtures.showingNeither),
  ),
  http.get("/api/game/consent-briefing", () => HttpResponse.json(briefing)),
  http.get("/api/game", () => HttpResponse.json(consentFixtures.game)),
  http.get("/api/consent-decisions/mine", () => HttpResponse.json(decisions)),
  http.post(
    "/api/consent-decisions",
    decide ??
      (async ({ request }) =>
        HttpResponse.json({
          ...(await request.json()),
          id: 22,
          consentBriefing: briefing,
          decidedAt: new Date().toISOString(),
        })),
  ),
  http.post("/api/game/join", () => HttpResponse.json(consentFixtures.game)),
];

// A player who has not answered yet
export const BetaTestBriefing = Template.bind({});
BetaTestBriefing.parameters = {
  msw: handlers({ briefing: consentFixtures.betaBriefing }),
};

export const ApprovedBriefing = Template.bind({});
ApprovedBriefing.parameters = {
  msw: handlers({ briefing: consentFixtures.approvedBriefing }),
};

// A player who answered this briefing before
export const AlreadyAnswered = Template.bind({});
AlreadyAnswered.parameters = {
  msw: handlers({
    briefing: consentFixtures.betaBriefing,
    decisions: consentFixtures.decisions,
  }),
};

// Submitting says that the briefing was replaced while the player was reading
export const BriefingReplaced = Template.bind({});
BriefingReplaced.parameters = {
  msw: handlers({
    briefing: consentFixtures.betaBriefing,
    decide: () =>
      HttpResponse.json(
        {
          type: "ConsentBriefingChangedException",
          message:
            'The consent briefing for game "Chem Cows" was replaced while you were reading it. Please read the new one, and decide again.',
        },
        { status: 409 },
      ),
  }),
};
