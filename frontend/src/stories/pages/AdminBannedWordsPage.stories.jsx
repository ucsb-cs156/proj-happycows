import React from "react";
import AdminBannedWordsPage from "main/pages/AdminBannedWordsPage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import { bannedWordsFixtures } from "fixtures/bannedWordsFixtures";
import { http, HttpResponse } from "msw";

export default {
  title: "pages/AdminBannedWordsPage",
  component: AdminBannedWordsPage,
};

const commonHandlers = [
  http.get("/api/currentUser", () => {
    return HttpResponse.json(apiCurrentUserFixtures.adminUser, {
      status: 200,
    });
  }),
  http.get("/api/systemInfo", () => {
    return HttpResponse.json(systemInfoFixtures.showingNeither, {
      status: 200,
    });
  }),
];

export const Empty = () => <AdminBannedWordsPage />;
Empty.parameters = {
  msw: [
    ...commonHandlers,
    http.get("/api/admin/bannedwords/all", () => {
      return HttpResponse.json([], { status: 200 });
    }),
  ],
};

export const ThreeWords = () => <AdminBannedWordsPage />;
ThreeWords.parameters = {
  msw: [
    ...commonHandlers,
    http.get("/api/admin/bannedwords/all", () => {
      return HttpResponse.json(bannedWordsFixtures.threeWords, {
        status: 200,
      });
    }),
    http.post("/api/admin/bannedwords/post", ({ request }) => {
      const word = new URL(request.url).searchParams.get("word");
      return HttpResponse.json(
        { id: 4, word: word.trim().toLowerCase() },
        { status: 200 },
      );
    }),
    http.delete("/api/admin/bannedwords", () => {
      return HttpResponse.json(
        { message: "BannedWord with id 1 deleted" },
        { status: 200 },
      );
    }),
  ],
};
