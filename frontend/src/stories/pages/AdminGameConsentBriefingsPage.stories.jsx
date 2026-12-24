import { Route, Routes } from "react-router";
import { http, HttpResponse } from "msw";

import AdminGameConsentBriefingsPage from "main/pages/AdminGameConsentBriefingsPage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { gameBriefingsFixtures } from "fixtures/gameBriefingsFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";

export default {
  title: "pages/AdminGameConsentBriefingsPage",
  component: AdminGameConsentBriefingsPage,
};

const Template = () => (
  <Routes location="/admin/game-consent-briefings/12">
    <Route
      path="/admin/game-consent-briefings/:gameId"
      element={<AdminGameConsentBriefingsPage />}
    />
  </Routes>
);

const story = (briefings) => {
  const result = Template.bind({});
  result.parameters = {
    msw: [
      http.get("/api/currentUser", () =>
        HttpResponse.json(apiCurrentUserFixtures.instructorUser),
      ),
      http.get("/api/systemInfo", () =>
        HttpResponse.json(systemInfoFixtures.showingNeither),
      ),
      http.get("/api/game/consent-briefings", () =>
        HttpResponse.json(briefings),
      ),
      http.put("/api/game/consent-briefings/:change", () =>
        HttpResponse.json({}),
      ),
      http.delete("/api/game/consent-briefings", () => HttpResponse.json({})),
    ],
  };
  return result;
};

export const Asking = story(gameBriefingsFixtures.asking);
export const NobodyHasAnsweredTheNewest = story(
  gameBriefingsFixtures.detachable,
);
export const HasStoppedAsking = story(gameBriefingsFixtures.stopped);
export const NoBriefings = story(gameBriefingsFixtures.none);
