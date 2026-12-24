import { http, HttpResponse } from "msw";

import BriefingOwner from "main/components/ConsentBriefings/BriefingOwner";
import { ownersFixtures } from "fixtures/ownersFixtures";

export default {
  title: "components/ConsentBriefings/BriefingOwner",
  component: BriefingOwner,
  parameters: {
    msw: [
      http.get("/api/admin/owners", () =>
        HttpResponse.json(ownersFixtures.owners),
      ),
      http.get("/api/game/all", () =>
        HttpResponse.json([
          { id: 12, name: "Chem Cows", consentBriefingId: 7 },
        ]),
      ),
      http.put("/api/admin/owners/briefing", () =>
        HttpResponse.json({ message: "Owner of consent briefing changed" }),
      ),
    ],
  },
};

const Template = (args) => <BriefingOwner {...args} />;

// The owner follows the game, so there is no button.
export const InAGame = Template.bind({});
InAGame.args = {
  briefing: { id: 7, gameId: 12, content: { title: "HappyCows study" } },
};

export const InNoGame = Template.bind({});
InNoGame.args = {
  briefing: { id: 8, gameId: null, content: { title: "HappyCows study" } },
};
