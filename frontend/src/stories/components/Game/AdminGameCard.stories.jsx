import React from "react";
import { http, HttpResponse } from "msw";

import AdminGameCard from "main/components/Game/AdminGameCard";
import { currentUserFixtures } from "fixtures/currentUserFixtures";
import gamePlusFixtures from "fixtures/gamePlusFixtures";
import { ownersFixtures } from "fixtures/ownersFixtures";

export default {
  title: "components/Game/AdminGameCard",
  component: AdminGameCard,
  parameters: {
    msw: [
      http.get("/api/admin/owners", () =>
        HttpResponse.json(ownersFixtures.owners),
      ),
    ],
  },
};

const Template = (args) => {
  return <AdminGameCard {...args} />;
};

export const Default = Template.bind({});

Default.args = {
  commonItem: gamePlusFixtures.threeGamePlus[0],
  currentUser: currentUserFixtures.adminUser,
};
