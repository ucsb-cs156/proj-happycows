import { useRef, useState } from "react";
import { Button, Modal } from "react-bootstrap";
import { useNavigate, Link } from "react-router";
import { toast } from "react-toastify";
import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import OurTable from "main/components/OurTable";
import { useBackend, useBackendMutation } from "main/utils/useBackend";
import { formatDateTime } from "main/utils/dateUtils";
import { describeStatus, useDescribeGame } from "main/utils/consentBriefings";
import BriefingOwner from "main/components/ConsentBriefings/BriefingOwner";
import {
  useAdminView,
  useOwnOnlyParams,
  useViewPath,
} from "main/utils/instructorView";

// Outside of the component, so that Cell is the same function each time the
// table is drawn. Otherwise, the window for changing the owner would close by
// itself. Only for admins: an instructor sees only their own briefings, and
// so does an admin in the instructor view (#500).
const OWNER_COLUMN = {
  Header: "Owner",
  id: "owner",
  Cell: ({ row }) => <BriefingOwner briefing={row.original} />,
};

export default function AdminConsentBriefingsPage() {
  const LIST_URL = "/api/consent-briefings";
  const PAGE_URL = useViewPath()("/admin/consent-briefings");
  const ownOnlyParams = useOwnOnlyParams();
  const isAdmin = useAdminView();
  const navigate = useNavigate();
  const [briefingToDelete, setBriefingToDelete] = useState(null);
  const duplicating = useRef(false);
  const { data: briefings } = useBackend(
    [LIST_URL, ownOnlyParams],
    // Stryker disable next-line StringLiteral: Axios defaults an empty method to GET.
    { method: "GET", url: LIST_URL, params: ownOnlyParams },
    [],
  );
  const describeGame = useDescribeGame();

  const duplicateMutation = useBackendMutation(
    (briefing) => ({
      method: "POST",
      url: `${LIST_URL}/${briefing.id}/clone`,
    }),
    {
      onSuccess: (briefing) => {
        toast("Consent briefing duplicated. This is the copy.");
        navigate(`${PAGE_URL}/${briefing.id}`);
      },
    },
    [LIST_URL],
  );
  const deleteMutation = useBackendMutation(
    (briefing) => ({
      method: "DELETE",
      url: `${LIST_URL}/${briefing.id}`,
    }),
    {
      onSuccess: () => {
        toast("Consent briefing deleted.");
        setBriefingToDelete(null);
      },
    },
    [LIST_URL],
  );
  const duplicateBriefing = (briefing, button) => {
    if (duplicating.current) {
      return;
    }
    duplicating.current = true;
    button.disabled = true;
    duplicateMutation.mutate(briefing, {
      onSettled: () => {
        duplicating.current = false;
      },
    });
  };

  const columns = [
    { Header: "ID", accessor: "id" },
    { Header: "Title", accessor: (row) => row.content?.title ?? "" },
    ...(isAdmin ? [OWNER_COLUMN] : []),
    {
      Header: "Created",
      accessor: "createdAt",
      Cell: ({ value }) => formatDateTime(value),
    },
    { Header: "Status", accessor: describeStatus },
    { Header: "Game", accessor: describeGame },
    {
      Header: "View",
      Cell: ({ row }) => (
        <Button
          variant="secondary"
          as={Link}
          to={`${PAGE_URL}/${row.original.id}`}
          data-testid={`ConsentBriefingsTable-row-${row.index}-view`}
        >
          View
        </Button>
      ),
    },
    {
      Header: "Edit",
      Cell: ({ row }) =>
        row.original.locked ? (
          <span data-testid={`ConsentBriefingsTable-row-${row.index}-edit`}>
            In a game
          </span>
        ) : (
          <Button
            variant="primary"
            as={Link}
            to={`${PAGE_URL}/${row.original.id}/edit`}
            data-testid={`ConsentBriefingsTable-row-${row.index}-edit`}
          >
            Edit
          </Button>
        ),
    },
    {
      Header: "Duplicate",
      Cell: ({ row }) => (
        <Button
          variant="outline-primary"
          onClick={(event) =>
            duplicateBriefing(row.original, event.currentTarget)
          }
          disabled={duplicateMutation.isLoading}
          data-testid={`ConsentBriefingsTable-row-${row.index}-duplicate`}
        >
          Duplicate
        </Button>
      ),
    },
    {
      Header: "Delete",
      Cell: ({ row }) =>
        row.original.locked ? (
          <span data-testid={`ConsentBriefingsTable-row-${row.index}-delete`}>
            In a game
          </span>
        ) : (
          <Button
            variant="danger"
            onClick={() => setBriefingToDelete(row.original)}
            data-testid={`ConsentBriefingsTable-row-${row.index}-delete`}
          >
            Delete
          </Button>
        ),
    },
  ];

  return (
    <BasicLayout>
      <div className="pt-2">
        <Button
          variant="primary"
          as={Link}
          to={`${PAGE_URL}/create`}
          className="float-end"
        >
          Create Consent Briefing
        </Button>
        <h1>Consent Briefings</h1>
        <OurTable
          data={briefings}
          columns={columns}
          testid="ConsentBriefingsTable"
        />
      </div>
      <Modal
        show={Boolean(briefingToDelete)}
        onHide={() => setBriefingToDelete(null)}
        data-testid="ConsentBriefings-delete-modal"
      >
        <Modal.Header closeButton>
          <Modal.Title>Delete consent briefing?</Modal.Title>
        </Modal.Header>
        <Modal.Body>This cannot be undone.</Modal.Body>
        <Modal.Footer>
          <Button variant="secondary" onClick={() => setBriefingToDelete(null)}>
            Cancel
          </Button>
          <Button
            variant="danger"
            disabled={deleteMutation.isLoading}
            onClick={() => deleteMutation.mutate(briefingToDelete)}
          >
            Delete briefing
          </Button>
        </Modal.Footer>
      </Modal>
    </BasicLayout>
  );
}
