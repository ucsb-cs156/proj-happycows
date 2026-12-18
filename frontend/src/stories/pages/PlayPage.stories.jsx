import React from "react";
import { Route, Routes } from "react-router";
import { http, HttpResponse } from "msw";

import PlayPage from "main/pages/PlayPage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import farmerFixtures from "fixtures/farmerFixtures";
import gamePlusFixtures from "fixtures/gamePlusFixtures";
import herdFixtures from "fixtures/herdFixtures";
import pagedProfitsFixtures from "fixtures/pagedProfitsFixtures";
import { chatMessageFixtures } from "fixtures/chatMessageFixtures";

export default {
  title: "pages/PlayPage",
  component: PlayPage,
};

export const Default = () => (
  <Routes location="/play/1">
    <Route path="/play/:gameId" element={<PlayPage />} />
  </Routes>
);

const user = apiCurrentUserFixtures.userOnly.user;
const gamePlus = {
  ...gamePlusFixtures.threeGamePlus[0],
  game: { ...gamePlusFixtures.threeGamePlus[0].game, showChat: true },
};
let farmer = {
  ...farmerFixtures.oneFarmer[0],
  userId: user.id,
  username: user.fullName,
  numOfCows: 10,
  cowHealth: 73.6415,
};
let herds = herdFixtures.severalHerds.map((herd) => ({
  ...herd,
  userId: user.id,
}));
let messages = [...chatMessageFixtures.threeChatMessages];
let nextHerdId = 13;
let nextHerdNumber = 3;

const updateHealth = () => {
  farmer.cowHealth = farmer.numOfCows
    ? herds.reduce((sum, herd) => sum + herd.numCows * herd.health, 0) /
      farmer.numOfCows
    : 0;
};

Default.parameters = {
  msw: [
    http.get("/api/currentUser", () =>
      HttpResponse.json(apiCurrentUserFixtures.userOnly),
    ),
    http.get("/api/systemInfo", () =>
      HttpResponse.json(systemInfoFixtures.showingNeither),
    ),
    http.get("/api/game/plus", () => HttpResponse.json(gamePlus)),
    http.get("/api/announcements/current", () => HttpResponse.json([])),
    http.get("/api/farmer/forcurrentuser", () => HttpResponse.json(farmer)),
    http.get("/api/herds/forcurrentuser", () => HttpResponse.json(herds)),
    http.get("/api/profits/paged/gameid", () =>
      HttpResponse.json(pagedProfitsFixtures.onePage),
    ),
    http.post("/api/farmeractivity/pageview", () => new HttpResponse(null)),
    http.put("/api/farmer/buy", ({ request }) => {
      const count = Number(new URL(request.url).searchParams.get("numCows"));
      const cost = count * gamePlus.game.cowPrice;
      if (cost > farmer.totalWealth) {
        return HttpResponse.json(
          { message: "You need more money!" },
          { status: 400 },
        );
      }
      farmer.totalWealth -= cost;
      farmer.numOfCows += count;
      farmer.cowsBought += count;
      herds.push({
        id: nextHerdId++,
        userId: user.id,
        gameId: 1,
        herdNumber: nextHerdNumber++,
        numCows: count,
        health: 100,
      });
      updateHealth();
      return HttpResponse.json(farmer);
    }),
    http.put("/api/farmer/sell", async ({ request }) => {
      const counts = await request.json();
      herds = herds
        .map((herd) => {
          const count = counts[herd.id] ?? 0;
          farmer.totalWealth +=
            (count * gamePlus.game.cowPrice * herd.health) / 100;
          farmer.numOfCows -= count;
          farmer.cowsSold += count;
          return { ...herd, numCows: herd.numCows - count };
        })
        .filter((herd) => herd.numCows > 0);
      updateHealth();
      return HttpResponse.json(farmer);
    }),
    http.get("/api/chat/get", () =>
      HttpResponse.json({ content: messages, totalElements: messages.length }),
    ),
    http.post("/api/chat/post", ({ request }) => {
      const message = {
        id: Math.max(...messages.map((item) => item.id)) + 1,
        userId: user.id,
        username: user.fullName,
        gameId: 1,
        timestamp: new Date().toISOString(),
        message: new URL(request.url).searchParams.get("content"),
      };
      messages = [...messages, message];
      return HttpResponse.json(message);
    }),
  ],
};
