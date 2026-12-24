import React from "react";
import OurTable from "main/components/OurTable";
import { Button } from "react-bootstrap";
import { useBackend } from "main/utils/useBackend";
import { useSearchParams, useParams } from "react-router";
import {
  formatPacificDate,
  formatPacificShortDate,
} from "main/utils/dateUtils";
import "main/components/Game/PagedProfitsTable.css";

const PagedProfitsTable = () => {
  const testId = "PagedProfitsTable";
  const refreshJobsIntervalMilliseconds = 5000;

  const [searchParams, setSearchParams] = useSearchParams();
  const selectedPage = parseInt(searchParams.get("pageNumber") || "0", 10);

  const PROFIT_PAGE_SIZE = 5;
  const { gameId, userId } = useParams();

  const isAdminView = userId !== undefined;

  const { data: page } = useBackend(
    // The game and the farmer are part of the key, so that one farmer's profits
    // are never shown on another farmer's page.
    [
      // Stryker disable next-line all
      isAdminView ? "/api/profits/paged" : "/api/profits/paged/gameid",
      gameId,
      userId,
      selectedPage,
    ],
    {
      // Stryker disable next-line all
      method: "GET",
      // Stryker disable next-line all
      url: isAdminView ? "/api/profits/paged" : "/api/profits/paged/gameid",
      params: {
        ...(isAdminView && { userId: userId }),
        gameId: gameId,
        pageNumber: selectedPage,
        pageSize: PROFIT_PAGE_SIZE,
      },
    },
    { content: [], totalPages: 0 },
    { refetchInterval: refreshJobsIntervalMilliseconds },
  );

  const testid = "PagedProfitsTable";

  const previousPageCallback = () => {
    return () => {
      setSearchParams({ pageNumber: (selectedPage - 1).toString() });
    };
  };

  const nextPageCallback = () => {
    return () => {
      setSearchParams({ pageNumber: (selectedPage + 1).toString() });
    };
  };

  const columns = [
    {
      Header: "Profit",
      accessor: "amount",
      Cell: ({ value }) => `$${value.toFixed(2)}`,
      width: 200,
    },
    {
      Header: "Date",
      accessor: "timestamp",
      // Without the year, which takes room that a phone does not have
      // (#458). The full date is in the tooltip.
      Cell: ({ value }) => (
        <span title={formatPacificDate(value)}>
          {formatPacificShortDate(value)}
        </span>
      ),
      width: 200,
    },
    {
      Header: "Health",
      accessor: "avgCowHealth",
      Cell: ({ value }) => `${value.toFixed(2) + "%"}`,
      width: 200,
    },
    {
      Header: "Cows",
      accessor: "numCows",
      width: 200,
    },
  ];

  const sortees = React.useMemo(
    () => [
      {
        id: "timestamp",
        desc: true,
      },
    ],
    [],
  );

  // The class gives the table smaller type and cells than other tables, so
  // that all four columns fit in the card on a phone and on a small laptop
  // (see PagedProfitsTable.css and #458). The buttons are in a row with
  // space between them and above the table.
  return (
    <div className="paged-profits-table" data-testid={`${testId}-container`}>
      <div
        className="d-flex align-items-center gap-2 mb-2"
        data-testid={`${testId}-buttons`}
      >
        <Button
          data-testid={`${testId}-previous-button`}
          onClick={previousPageCallback()}
          disabled={selectedPage === 0}
        >
          Previous
        </Button>
        <Button
          data-testid={`${testId}-next-button`}
          onClick={nextPageCallback()}
          disabled={
            page.totalPages === 0 || selectedPage === page.totalPages - 1
          }
        >
          Next
        </Button>
        <span className="ms-auto">Page: {selectedPage + 1}</span>
      </div>
      <div
        data-testid="PagedProfitsTable-CSS"
        style={{
          display: "flex",
          overflow: "auto",
        }}
      >
        <OurTable
          data={page.content}
          columns={columns}
          testid={testid}
          initialState={{ sortBy: sortees }}
        />
      </div>
    </div>
  );
};

export default PagedProfitsTable;
