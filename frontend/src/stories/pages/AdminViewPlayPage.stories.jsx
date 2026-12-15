import React from "react";
import { Route, Routes } from "react-router";
import { http, HttpResponse } from "msw";

import AdminViewPlayPage from "main/pages/AdminViewPlayPage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import farmerFixtures from "fixtures/farmerFixtures";
import gamePlusFixtures from "fixtures/gamePlusFixtures";
import herdFixtures from "fixtures/herdFixtures";
import pagedProfitsFixtures from "fixtures/pagedProfitsFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";

export default {
  title: "pages/AdminViewPlayPage",
  component: AdminViewPlayPage,
};

export const Default = () => (
  <Routes location="/admin/play/1/user/1">
    <Route
      path="/admin/play/:gameId/user/:userId"
      element={<AdminViewPlayPage />}
    />
  </Routes>
);

Default.parameters = {
  msw: [
    http.get("/api/currentUser", () =>
      HttpResponse.json(apiCurrentUserFixtures.adminUser),
    ),
    http.get("/api/systemInfo", () =>
      HttpResponse.json(systemInfoFixtures.showingNeither),
    ),
    http.get("/api/game/plus", () =>
      HttpResponse.json(gamePlusFixtures.threeGamePlus[0]),
    ),
    http.get("/api/announcements/current", () => HttpResponse.json([])),
    http.get("/api/farmer", () =>
      HttpResponse.json(farmerFixtures.oneFarmer[0]),
    ),
    http.get("/api/herds", () => HttpResponse.json(herdFixtures.severalHerds)),
    http.get("/api/profits/paged", () =>
      HttpResponse.json(pagedProfitsFixtures.onePage),
    ),
  ],
};
