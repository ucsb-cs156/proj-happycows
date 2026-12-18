import { useState } from "react";
import { Button, Modal } from "react-bootstrap";
import { useNavigate } from "react-router";
import { toast } from "react-toastify";
import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import OurTable from "main/components/OurTable";
import { useBackend, useBackendMutation } from "main/utils/useBackend";
import { formatDateTime } from "main/utils/dateUtils";

const LIST_URL = "/api/consent-briefings";
const PAGE_URL = "/admin/consent-briefings";

export default function AdminConsentBriefingsPage() {
  const navigate = useNavigate();
  const [briefingToDelete, setBriefingToDelete] = useState(null);
  const [cloningBriefingId, setCloningBriefingId] = useState(null);
  const { data: briefings = [] } = useBackend(
    [LIST_URL],
    { method: "GET", url: LIST_URL },
    [],
  );

  const cloneMutation = useBackendMutation(
    (briefing) => ({
      method: "POST",
      url: `${LIST_URL}/${briefing.id}/clone`,
    }),
    {
      onSuccess: (briefing) => {
        toast("Consent briefing cloned. The copy is in beta test mode.");
        navigate(`${PAGE_URL}/${briefing.id}/edit`);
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
  const cloneBriefing = (briefing, button) => {
    button.disabled = true;
    setCloningBriefingId(briefing.id);
    cloneMutation.mutate(briefing, {
      onSettled: () => {
        button.disabled = false;
        setCloningBriefingId(null);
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
      id: "View",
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
      id: "Edit",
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
      Header: "Clone",
      id: "Clone",
      Cell: ({ row }) => (
        <Button
          variant="outline-primary"
          onClick={(event) => cloneBriefing(row.original, event.currentTarget)}
          disabled={cloneMutation.isLoading || cloningBriefingId !== null}
          data-testid={`ConsentBriefingsTable-row-${row.index}-clone`}
        >
          Clone
        </Button>
      ),
    },
    {
      Header: "Delete",
      id: "Delete",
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
