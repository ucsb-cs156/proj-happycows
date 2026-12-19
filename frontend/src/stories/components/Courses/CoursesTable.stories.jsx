import React from "react";
import { http, HttpResponse } from "msw";

import CoursesTable from "main/components/Courses/CoursesTable";
import { coursesFixtures } from "fixtures/coursesFixtures";
import { currentUserFixtures } from "fixtures/currentUserFixtures";
import { ownersFixtures } from "fixtures/ownersFixtures";

export default {
  title: "components/Courses/CoursesTable",
  component: CoursesTable,
  parameters: {
    msw: [
      http.get("/api/admin/owners", () =>
        HttpResponse.json(ownersFixtures.owners),
      ),
    ],
  },
};

const Template = (args) => <CoursesTable {...args} />;

export const Empty = Template.bind({});
Empty.args = {
  courses: [],
};

export const ThreeCourses = Template.bind({});
ThreeCourses.args = {
  courses: coursesFixtures.threeCourses,
  currentUser: currentUserFixtures.userOnly,
};

export const ThreeCoursesAdmin = Template.bind({});
ThreeCoursesAdmin.args = {
  courses: coursesFixtures.threeCourses,
  currentUser: currentUserFixtures.adminUser,
};

export const ThreeCoursesInstructor = Template.bind({});
ThreeCoursesInstructor.args = {
  courses: coursesFixtures.threeCourses,
  currentUser: currentUserFixtures.instructorUser,
};

export const OneCourseAdmin = Template.bind({});
OneCourseAdmin.args = {
  courses: coursesFixtures.oneCourse,
  currentUser: currentUserFixtures.adminUser,
};
