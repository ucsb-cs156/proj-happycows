import React from "react";
import AdminCoursesIndexPage from "main/pages/AdminCoursesIndexPage";

import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { ownersFixtures } from "fixtures/ownersFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import { http, HttpResponse } from "msw";
import coursesFixtures from "fixtures/coursesFixtures";

export default {
  title: "pages/AdminCoursesIndexPage",
  component: AdminCoursesIndexPage,
};

export const adminThreeCoursesIndexPage = () => <AdminCoursesIndexPage />;

adminThreeCoursesIndexPage.parameters = {
  msw: [
    http.get("/api/admin/owners", () =>
      HttpResponse.json(ownersFixtures.owners),
    ),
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
    http.get("/api/course/managed", () => {
      return HttpResponse.json(coursesFixtures.threeCourses, {
        status: 200,
      });
    }),
  ],
};

// An instructor sees only the courses they own, and no owners
export const instructorOneCourseIndexPage = () => <AdminCoursesIndexPage />;

instructorOneCourseIndexPage.parameters = {
  msw: [
    http.get("/api/currentUser", () =>
      HttpResponse.json(apiCurrentUserFixtures.instructorUser),
    ),
    http.get("/api/systemInfo", () =>
      HttpResponse.json(systemInfoFixtures.showingNeither),
    ),
    http.get("/api/course/managed", () =>
      HttpResponse.json(coursesFixtures.oneCourse),
    ),
  ],
};
