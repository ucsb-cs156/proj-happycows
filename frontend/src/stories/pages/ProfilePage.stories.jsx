import React from "react";
import { http, HttpResponse } from "msw";

import ProfilePage from "main/pages/ProfilePage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import { consentFixtures } from "fixtures/consentFixtures";

export default {
  title: "pages/ProfilePage",
  component: ProfilePage,
};

const Template = () => <ProfilePage />;

const handlers = (decisions) => [
  http.get("/api/currentUser", () =>
    HttpResponse.json(apiCurrentUserFixtures.userOnly),
  ),
  http.get("/api/systemInfo", () =>
    HttpResponse.json(systemInfoFixtures.showingNeither),
  ),
  http.get("/api/consent-decisions/mine", () => HttpResponse.json(decisions)),
];

// A player who was asked about three games, one of which was deleted
export const WithResearchConsent = Template.bind({});
WithResearchConsent.parameters = {
  msw: handlers(consentFixtures.decisionsAboutThreeGames),
};

// A player who was never asked: no Research consent section
export const NeverAsked = Template.bind({});
NeverAsked.parameters = { msw: handlers([]) };
