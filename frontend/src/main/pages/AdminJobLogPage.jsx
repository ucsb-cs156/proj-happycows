import React from "react";
import { useNavigate, useParams } from "react-router";
import { Button } from "react-bootstrap";
import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import { useBackend } from "main/utils/useBackend";
import { isInstructorOnly, useCurrentUser } from "main/utils/currentUser";

// Full log for one job. The jobs table only shows a preview of the most
// recent lines (lib-jobs v0.2.0+ stores logs one row per line in job_logs);
// GET /api/jobs/logs/{id} returns the whole thing as plain text. An instructor
// can get only the log of a job that they started on their own game.
const AdminJobLogPage = () => {
  const { id } = useParams();
  const navigate = useNavigate();

  const { data: currentUser } = useCurrentUser();
  const logUrl = isInstructorOnly(currentUser)
    ? `/api/jobs/mine/logs/${id}`
    : `/api/jobs/logs/${id}`;

  // Stryker disable all : hard to test for query caching
  const { data: jobLog } = useBackend([logUrl], {
    method: "GET",
    url: logUrl,
  });
  // Stryker restore all

  return (
    <BasicLayout>
      <Button
        onClick={() => navigate("/admin/jobs")}
        data-testid="AdminJobLogPage-back-button"
      >
        Back to Job List
      </Button>
      <h2 className="p-3">Log for Job {id}</h2>
      {jobLog === undefined ? (
        <p data-testid="AdminJobLogPage-loading">Loading...</p>
      ) : (
        <pre data-testid="AdminJobLogPage-log">{jobLog}</pre>
      )}
    </BasicLayout>
  );
};

export default AdminJobLogPage;
