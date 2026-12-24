import React from "react";
import { http, HttpResponse } from "msw";

import Owner from "main/components/Owners/Owner";
import { ownersFixtures } from "fixtures/ownersFixtures";

export default {
  title: "components/Owners/Owner",
  component: Owner,
  parameters: {
    msw: [
      http.get("/api/admin/owners", () =>
        HttpResponse.json(ownersFixtures.owners),
      ),
      http.put("/api/admin/owners/game", () =>
        HttpResponse.json({ message: "Owner of game changed" }),
      ),
      http.put("/api/admin/owners/briefing", () =>
        HttpResponse.json({ message: "Owner of consent briefing changed" }),
      ),
    ],
  },
};

const Template = (args) => <Owner {...args} />;

export const Instructor = Template.bind({});
Instructor.args = { kind: "game", id: 1, name: "Chem Cows" };

export const FormerInstructor = Template.bind({});
FormerInstructor.args = { kind: "game", id: 2, name: "Chem Cows" };

export const NoOwner = Template.bind({});
NoOwner.args = { kind: "game", id: 3, name: "Chem Cows" };

export const BriefingInNoGame = Template.bind({});
BriefingInNoGame.args = { kind: "briefing", id: 8, name: "HappyCows study" };

// A briefing in a game has the owner of the game, so it has no button.
export const BriefingInAGame = Template.bind({});
BriefingInAGame.args = {
  kind: "briefing",
  id: 7,
  name: "HappyCows study",
  ownerOf: "Chem Cows",
};
