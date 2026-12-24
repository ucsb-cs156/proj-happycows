import OurTable from "main/components/OurTable";
import PageSizeSelector from "main/components/Utils/PageSizeSelector";
import usePageSize from "main/utils/usePageSize";
import { Link } from "react-router";
import { Button } from "react-bootstrap";
import { useBackendMutation } from "main/utils/useBackend";
import { useQueryClient } from "react-query";
import { useViewPath } from "main/utils/instructorView";

const PAGE_SIZE_OPTIONS = [20, 50, 100, 200, 500];
const DEFAULT_PAGE_SIZE = 20;
const PAGE_SIZE_STORAGE_KEY = "leaderboard-page-size";

// should take in a players list from a game. isAdminView (true only for an
// admin NOT viewing the leaderboard in "Student View" - see DashboardPage)
// and isCourseLinkedGame (activity is never tracked for a game with no
// course) together control whether the admin-only Activity column is shown
// at all; within that column, a farmer who isn't a student on the course's
// roster (row.student === false) gets "Not a student" instead of a button,
// since no activity is tracked for them either. See issue #291.
export default function LeaderboardTable({
  leaderboardUsers,
  isAdminView,
  isCourseLinkedGame,
  gameId,
}) {
  const queryClient = useQueryClient();
  const viewPath = useViewPath();
  const removeFarmer = useBackendMutation(
    (userId) => ({
      method: "DELETE",
      url: `/api/game/${gameId}/users/${userId}`,
    }),
    {
      onSuccess: () => {
        queryClient.invalidateQueries([
          `/api/farmer/game/all?gameId=${gameId}`,
        ]);
        queryClient.invalidateQueries([`/api/game/plus?id=${gameId}`]);
      },
    },
  );
  const [pageSize, handlePageSizeChange] = usePageSize({
    storageKey: PAGE_SIZE_STORAGE_KEY,
    options: PAGE_SIZE_OPTIONS,
    defaultPageSize: DEFAULT_PAGE_SIZE,
  });

  const USD = new Intl.NumberFormat("en-US", {
    style: "currency",
    currency: "USD",
  });

  const columns = [
    {
      Header: "Farmer",
      accessor: (row, _rowIndex) => {
        const url = viewPath(`/admin/play/${row.gameId}/user/${row.userId}`);
        return <Link to={url}>{row.username}</Link>;
      },
    },
    ...(isAdminView && isCourseLinkedGame
      ? [
          {
            Header: "Activity",
            accessor: (row, _rowIndex) => {
              if (!row.student) {
                return (
                  <span
                    data-testid={`LeaderboardTable-cell-row-${_rowIndex}-col-Activity-not-a-student`}
                  >
                    Not a student
                  </span>
                );
              }
              const url = viewPath(
                `/admin/farmeractivity/${row.gameId}/user/${row.userId}`,
              );
              return (
                <Button
                  as={Link}
                  to={url}
                  variant="outline-secondary"
                  size="sm"
                  data-testid={`LeaderboardTable-cell-row-${_rowIndex}-col-Activity-button`}
                >
                  Activity
                </Button>
              );
            },
          },
        ]
      : []),
    {
      Header: "Total Wealth",
      accessor: "totalWealth",
      Cell: (props) => {
        return (
          <div style={{ textAlign: "right" }}>{USD.format(props.value)}</div>
        );
      },
    },
    {
      Header: "Cows Owned",
      accessor: "numOfCows",
      Cell: (props) => {
        return <div style={{ textAlign: "right" }}>{props.value}</div>;
      },
    },
    {
      Header: "Cow Health",
      accessor: "cowHealth",
      Cell: (props) => {
        return (
          <div style={{ textAlign: "right" }}>
            {typeof props.value === "number"
              ? props.value.toFixed(2)
              : props.value}
          </div>
        );
      },
    },
    {
      Header: "Cows Bought",
      accessor: "cowsBought",
      Cell: (props) => {
        return <div style={{ textAlign: "right" }}>{props.value}</div>;
      },
    },
    {
      Header: "Cows Sold",
      accessor: "cowsSold",
      Cell: (props) => {
        return <div style={{ textAlign: "right" }}>{props.value}</div>;
      },
    },
    {
      Header: "Cow Deaths",
      accessor: "cowDeaths",
      Cell: (props) => {
        return <div style={{ textAlign: "right" }}>{props.value}</div>;
      },
    },
    ...(isAdminView
      ? [
          {
            Header: "Remove",
            accessor: (row) => (
              <Button
                variant="danger"
                size="sm"
                onClick={() => {
                  if (
                    window.confirm(`Remove ${row.username} from this game?`)
                  ) {
                    removeFarmer.mutate(row.userId);
                  }
                }}
              >
                Remove
              </Button>
            ),
          },
        ]
      : []),
  ];

  const testid = "LeaderboardTable";

  return (
    <>
      <PageSizeSelector
        value={pageSize}
        onChange={handlePageSizeChange}
        options={PAGE_SIZE_OPTIONS}
        testid={`${testid}-page-size-selector`}
      />
      <OurTable
        data={leaderboardUsers}
        columns={columns}
        testid={testid}
        pageSize={pageSize}
      />
    </>
  );
}
