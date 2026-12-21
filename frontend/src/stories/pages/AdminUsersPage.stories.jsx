import React from "react";
import { http, HttpResponse } from "msw";
import AdminUsersPage from "main/pages/AdminUsersPage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import usersFixtures from "fixtures/usersFixtures";

export default {
  title: "pages/AdminUsersPage",
  component: AdminUsersPage,
};

const givenNames = [
  "Ana",
  "Bea",
  "Cal",
  "Dee",
  "Eli",
  "Fay",
  "Gus",
  "Hal",
  "Ivy",
];
const familyNames = ["Gaucho", "Storke", "Isla", "Vista", "Goleta"];

// 45 made-up users, for a server that searches, sorts and pages them
const users = Array.from({ length: 45 }, (_, i) => {
  const givenName = givenNames[i % givenNames.length];
  const familyName = familyNames[i % familyNames.length];
  return {
    ...usersFixtures.threeUsers[2],
    id: i + 1,
    givenName,
    familyName,
    fullName: `${givenName} ${familyName}`,
    email: `${givenName.toLowerCase()}${i + 1}@ucsb.edu`,
    admin: i % 10 === 0,
    instructor: i % 7 === 0,
    suspended: i % 9 === 0,
  };
});

const onePage = (request, search) => {
  const params = new URL(request.url).searchParams;
  const page = Number(params.get("page"));
  const pageSize = Number(params.get("pageSize"));
  const sortField = params.get("sortField");
  const direction = params.get("sortDirection") === "DESC" ? -1 : 1;
  const text = (search ?? "").toLowerCase();
  const matching = users
    .filter((user) =>
      [user.email, user.givenName, user.familyName, user.fullName].some(
        (field) => field.toLowerCase().includes(text),
      ),
    )
    .sort(
      (a, b) =>
        direction * String(a[sortField]).localeCompare(String(b[sortField])) ||
        a.id - b.id,
    );
  return HttpResponse.json({
    content: matching.slice(page * pageSize, (page + 1) * pageSize),
    totalElements: matching.length,
    totalPages: Math.ceil(matching.length / pageSize),
  });
};

const Template = () => <AdminUsersPage />;

export const FortyFiveUsers = Template.bind({});
FortyFiveUsers.parameters = {
  msw: [
    http.get("/api/currentUser", () =>
      HttpResponse.json(apiCurrentUserFixtures.adminUser),
    ),
    http.get("/api/systemInfo", () =>
      HttpResponse.json(systemInfoFixtures.showingNeither),
    ),
    http.get("/api/admin/users", ({ request }) => onePage(request, "")),
    http.get("/api/admin/users/q", ({ request }) =>
      onePage(request, new URL(request.url).searchParams.get("searchString")),
    ),
    http.post("/api/admin/users/:action", () =>
      HttpResponse.json({ message: "Done" }),
    ),
  ],
};
