import { useRef } from "react";
import { Button, ButtonGroup } from "react-bootstrap";
import { useNavigate, useParams } from "react-router";
import { toast } from "react-toastify";
import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import ConsentBriefingView from "main/components/ConsentBriefings/ConsentBriefingView";
import { useBackend, useBackendMutation } from "main/utils/useBackend";
import { formatDateTime } from "main/utils/dateUtils";

export default function AdminViewConsentBriefingPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const duplicating = useRef(false);
  const { data: briefing } = useBackend([`/api/consent-briefings/${id}`], {
    // Stryker disable next-line StringLiteral: Axios defaults an empty method to GET.
    method: "GET",
    url: `/api/consent-briefings/${id}`,
  });
  const duplicateMutation = useBackendMutation(
    () => ({
      method: "POST",
      url: `/api/consent-briefings/${id}/clone`,
    }),
    {
      onSuccess: (copy) => {
        toast("Consent briefing duplicated. This is the copy.");
        navigate(`/admin/consent-briefings/${copy.id}`);
      },
    },
    ["/api/consent-briefings"],
  );
  const duplicateBriefing = (button) => {
    if (duplicating.current) {
      return;
    }
    duplicating.current = true;
    button.disabled = true;
    duplicateMutation.mutate(undefined, {
      onSettled: () => {
        duplicating.current = false;
      },
    });
  };

  return (
    <BasicLayout>
      <ButtonGroup className="mb-3">
        <Button variant="secondary" href="/admin/consent-briefings">
          All Consent Briefings
        </Button>
        {briefing && !briefing.locked && (
          <Button
            variant="primary"
            href={`/admin/consent-briefings/${briefing.id}/edit`}
          >
            Edit
          </Button>
        )}
        {briefing && (
          <Button
            variant="outline-primary"
            onClick={(event) => duplicateBriefing(event.currentTarget)}
            disabled={duplicateMutation.isLoading}
          >
            Duplicate
          </Button>
        )}
      </ButtonGroup>
      {briefing && (
        <>
          <h1>{briefing.content?.title || "Consent Briefing"}</h1>
          {briefing.locked && (
            <p className="alert alert-info" role="note">
              This briefing is locked because it is attached to a game. It
              cannot be edited or deleted; preserving its content keeps the
              consent version associated with that game unchanged.
            </p>
          )}
          <p>
            ID: {briefing.id}
            {briefing.clonedFromId != null &&
              ` (duplicated from ${briefing.clonedFromId})`}{" "}
            · Owner ID: {briefing.ownerId} · Created:{" "}
            {formatDateTime(briefing.createdAt)} ·{" "}
            {briefing.locked ? "Locked" : "Unlocked"}
          </p>
          <ConsentBriefingView briefing={briefing} />
        </>
      )}
    </BasicLayout>
  );
}
