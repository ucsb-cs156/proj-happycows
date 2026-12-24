import React from "react";
import { Route, Routes } from "react-router";
import { http, HttpResponse } from "msw";

import AdminResearchDataPage from "main/pages/AdminResearchDataPage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import gamePlusFixtures from "fixtures/gamePlusFixtures";
import { researchDataFixtures } from "fixtures/researchDataFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";

export default {
  title: "pages/AdminResearchDataPage",
  component: AdminResearchDataPage,
};

const Template = () => (
  <Routes location="/admin/researchdata/3">
    <Route
      path="/admin/researchdata/:gameId"
      element={<AdminResearchDataPage />}
    />
  </Routes>
);

const handlers = (files, leftOut, makeFile) => [
  http.get("/api/currentUser", () =>
    HttpResponse.json(apiCurrentUserFixtures.adminUser),
  ),
  http.get("/api/systemInfo", () =>
    HttpResponse.json(systemInfoFixtures.showingNeither),
  ),
  http.get("/api/game/plus", () =>
    HttpResponse.json(gamePlusFixtures.threeGamePlus[0]),
  ),
  http.get("/api/admin/research-data/files", () => HttpResponse.json(files)),
  http.get("/api/admin/research-data/left-out", () =>
    HttpResponse.json(leftOut),
  ),
  http.post("/api/admin/research-data/file", makeFile),
  http.post("/api/admin/research-data/names", makeFile),
];

// Making a file, or the list of names, is refused, as when the game has not
// ended.
export const NoFilesYet = Template.bind({});
NoFilesYet.parameters = {
  msw: handlers([], 0, () =>
    HttpResponse.json(
      {
        type: "ResearchDataRefusedException",
        message:
          "The data for this game can be downloaded only after its last date.",
      },
      { status: 400 },
    ),
  ),
};

// Two of the files need replacing, and some players agreed only to a test.
// Making a file, or the list of names, downloads an empty one.
export const SomeFilesNeedReplacing = Template.bind({});
SomeFilesNeedReplacing.parameters = {
  msw: handlers(
    researchDataFixtures.files,
    4,
    () =>
      new HttpResponse(new Blob([]), {
        headers: {
          "Content-Type": "application/zip",
          "Content-Disposition": "attachment; filename=research-data.zip",
        },
      }),
  ),
};
