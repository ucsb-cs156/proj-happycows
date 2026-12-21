import { useRef, useState } from "react";
import { Button, Modal } from "react-bootstrap";
import { useNavigate } from "react-router";
import { toast } from "react-toastify";
import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import OurTable from "main/components/OurTable";
import { useBackend, useBackendMutation } from "main/utils/useBackend";
import { formatDateTime } from "main/utils/dateUtils";

export default function AdminConsentBriefingsPage() {
  const LIST_URL = "/api/consent-briefings";
  const PAGE_URL = "/admin/consent-briefings";
  const navigate = useNavigate();
  const [briefingToDelete, setBriefingToDelete] = useState(null);
  const duplicating = useRef(false);
  const { data: briefings } = useBackend(
    [LIST_URL],
    // Stryker disable next-line StringLiteral: Axios defaults an empty method to GET.
    { method: "GET", url: LIST_URL },
    [],
  );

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
    { Header: "Owner ID", accessor: "ownerId" },
    {
      Header: "Created",
      accessor: "createdAt",
      Cell: ({ value }) => formatDateTime(value),
    },
    {
      Header: "Beta state",
      accessor: "betaTestMode",
      Cell: ({ value }) => (value ? "Beta testing" : "Approved"),
    },
    {
      Header: "Locked",
      accessor: "locked",
      Cell: ({ value }) => (value ? "Locked" : "Unlocked"),
    },
    {
      Header: "View",
      Cell: ({ row }) => (
        <Button
          variant="secondary"
          href={`${PAGE_URL}/${row.original.id}`}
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
            Locked
          </span>
        ) : (
          <Button
            variant="primary"
            href={`${PAGE_URL}/${row.original.id}/edit`}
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
            Locked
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
          href={`${PAGE_URL}/create`}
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
        <Modal.Body>
          This cannot be undone. Locked briefings cannot be deleted.
        </Modal.Body>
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
