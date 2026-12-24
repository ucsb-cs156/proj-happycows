import React from "react";

import { action } from "storybook/actions";
import { http, HttpResponse } from "msw";
import GameForm from "main/components/Game/GameForm";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import { coursesFixtures } from "fixtures/coursesFixtures";

export default {
  title: "components/Game/GameForm",
  component: GameForm,
};

const Template = (args) => {
  return <GameForm {...args} />;
};

export const Uncontrolled = Template.bind({});

Uncontrolled.args = {
  submitAction: action("submit"),
};

// See issue #499: an admin creates a game for somebody else. Choosing a course
// gives the game the owner of the course, and the consent briefings that are
// offered follow the owner.
export const AdminChoosesTheOwner = Template.bind({});

AdminChoosesTheOwner.args = {
  submitAction: action("submit"),
  chooseOwner: true,
};

AdminChoosesTheOwner.parameters = {
  msw: [
    http.get("/api/currentUser", () =>
      HttpResponse.json(apiCurrentUserFixtures.adminUser),
    ),
    http.get("/api/systemInfo", () =>
      HttpResponse.json(systemInfoFixtures.showingNeither),
    ),
    http.get("/api/admin/owners", () =>
      HttpResponse.json({
        people: [
          { id: 1, fullName: "Ada Admin", email: "ada@ucsb.edu", canOwn: true },
          {
            id: 2,
            fullName: "Ines Instructor",
            email: "i@ucsb.edu",
            canOwn: true,
          },
        ],
        courses: { 1: 2 },
        games: {},
      }),
    ),
    http.get("/api/course/managed", () =>
      HttpResponse.json(coursesFixtures.threeCourses),
    ),
    http.get("/api/consent-briefings", () =>
      HttpResponse.json([
        {
          id: 3,
          ownerId: 1,
          gameId: null,
          betaTestMode: true,
          content: { title: "Ada's study" },
        },
        {
          id: 4,
          ownerId: 2,
          gameId: null,
          betaTestMode: false,
          content: { title: "Ines's study" },
        },
      ]),
    ),
  ],
};
