import React from "react";
import { http, HttpResponse } from "msw";
import { action } from "storybook/actions";

import PlayPageLayout from "main/components/Game/PlayPageLayout";
import { currentUserFixtures } from "fixtures/currentUserFixtures";
import farmerFixtures from "fixtures/farmerFixtures";
import gamePlusFixtures from "fixtures/gamePlusFixtures";
import herdFixtures from "fixtures/herdFixtures";
import pagedProfitsFixtures from "fixtures/pagedProfitsFixtures";

export default {
  title: "components/Game/PlayPageLayout",
  component: PlayPageLayout,
  parameters: {
    msw: [
      http.get("/api/profits/paged/gameid", () =>
        HttpResponse.json(pagedProfitsFixtures.onePage),
      ),
    ],
  },
};

const Template = (args) => <PlayPageLayout {...args} />;

const farmerWithHealth = (cowHealth) => ({
  ...farmerFixtures.oneFarmer[0],
  cowHealth,
});

const ownFarm = {
  testid: "PlayPageLayout",
  gameId: 1,
  currentUser: currentUserFixtures.userOnly,
  gamePlus: gamePlusFixtures.threeGamePlus[0],
  currentAnnouncements: [],
  farmer: farmerWithHealth(98),
  herds: {
    data: herdFixtures.severalHerds,
    isLoading: false,
    isError: false,
    refetch: action("refetch"),
  },
  showFarm: true,
  showChat: true,
  onBuyClick: action("onBuyClick"),
  onSellClick: action("onSellClick"),
};

export const OwnFarm = Template.bind({});
OwnFarm.args = ownFarm;

export const ReadOnly = Template.bind({});
ReadOnly.args = { ...ownFarm, readOnly: true };

export const UnhealthyCows = Template.bind({});
UnhealthyCows.args = { ...ownFarm, farmer: farmerWithHealth(30) };

export const FarmNotShown = Template.bind({});
FarmNotShown.args = {
  ...ownFarm,
  showFarm: false,
  showChat: false,
  banner: <h1>You have yet to join this game!</h1>,
};
