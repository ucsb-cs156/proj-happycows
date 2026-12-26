import React from "react";
import { useBackend } from "main/utils/useBackend";

import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import CoursesTable from "main/components/Courses/CoursesTable";
import { useCurrentUser } from "main/utils/currentUser";
import { useOwnOnlyParams, useViewPath } from "main/utils/instructorView";
import { Button } from "react-bootstrap";
import { Link } from "react-router";

export default function AdminCoursesIndexPage() {
  const { data: currentUser } = useCurrentUser();
  const viewPath = useViewPath();

  // Every course for an admin, and their own courses for an instructor and in
  // the instructor view (#500)
  const params = useOwnOnlyParams();
  // Stryker disable  all
  const {
    data: courses,
    error: _error,
    status: _status,
  } = useBackend(
    ["/api/course/managed", params],
    { method: "GET", url: "/api/course/managed", params },
    [],
  );
  // Stryker restore  all

  const createButton = () => {
    return (
      <Button
        variant="primary"
        as={Link}
        to={viewPath("/admin/createcourses")}
        style={{ float: "right" }}
      >
        Create New Course
      </Button>
    );
  };

  return (
    <BasicLayout>
      <div className="pt-2">
        {createButton()}
        <h1>Courses</h1>
        <CoursesTable courses={courses} currentUser={currentUser} />
      </div>
    </BasicLayout>
  );
}
