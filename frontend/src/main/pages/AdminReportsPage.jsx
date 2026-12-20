import React from "react";
import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import { useBackend } from "main/utils/useBackend";
import { isInstructorOnly, useCurrentUser } from "main/utils/currentUser";
import ReportTable from "main/components/Reports/ReportTable";

export default function AdminReportsPage() {
  const { data: currentUser } = useCurrentUser();
  const ownGamesOnly = isInstructorOnly(currentUser);
  const reportsUrl = ownGamesOnly ? "/api/reports/managed" : "/api/reports";

  // The key starts with "/api/reports" because ReportTable updates that key
  // after it deletes a report.
  // Stryker disable  all
  const {
    data: reports,
    error: _error,
    status: _status,
  } = useBackend(
    ["/api/reports", reportsUrl],
    { method: "GET", url: reportsUrl },
    [],
  );
  // Stryker restore all

  return (
    <BasicLayout>
      <div className="pt-2">
        <h1>Instructor Reports</h1>
        <ReportTable reports={reports} canPurge={!ownGamesOnly} />
      </div>
    </BasicLayout>
  );
}
