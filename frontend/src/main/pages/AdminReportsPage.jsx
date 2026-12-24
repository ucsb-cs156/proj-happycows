import React from "react";
import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import { useBackend } from "main/utils/useBackend";
import { useInstructorView } from "main/utils/instructorView";
import ReportTable from "main/components/Reports/ReportTable";

export default function AdminReportsPage() {
  // Only the reports on your own games in the instructor view, for an admin
  // too, and without Purge (#500)
  const ownGamesOnly = useInstructorView();
  const reportsUrl = ownGamesOnly ? "/api/reports/managed" : "/api/reports";
  const params = ownGamesOnly ? { ownOnly: true } : {};

  // The key starts with "/api/reports" because ReportTable updates that key
  // after it deletes a report.
  // Stryker disable  all
  const {
    data: reports,
    error: _error,
    status: _status,
  } = useBackend(
    ["/api/reports", reportsUrl, params],
    { method: "GET", url: reportsUrl, params },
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
