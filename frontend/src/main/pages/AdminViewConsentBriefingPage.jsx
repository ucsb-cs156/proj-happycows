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
  const cloning = useRef(false);
  const { data: briefing } = useBackend([`/api/consent-briefings/${id}`], {
    // Stryker disable next-line StringLiteral: Axios defaults an empty method to GET.
    method: "GET",
    url: `/api/consent-briefings/${id}`,
  });
  const cloneMutation = useBackendMutation(
    () => ({
      method: "POST",
      url: `/api/consent-briefings/${id}/clone`,
    }),
    {
      onSuccess: (copy) => {
        toast("Consent briefing cloned in beta test mode.");
        navigate(`/admin/consent-briefings/${copy.id}/edit`);
      },
    },
    ["/api/consent-briefings"],
  );
  const cloneBriefing = (button) => {
    if (cloning.current) {
      return;
    }
    cloning.current = true;
    button.disabled = true;
    cloneMutation.mutate(undefined, {
      onSettled: () => {
        cloning.current = false;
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
            onClick={(event) => cloneBriefing(event.currentTarget)}
            disabled={cloneMutation.isLoading}
          >
            Clone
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
            Owner ID: {briefing.ownerId} · Created:{" "}
            {formatDateTime(briefing.createdAt)} ·{" "}
            {briefing.locked ? "Locked" : "Unlocked"}
          </p>
          <ConsentBriefingView briefing={briefing} />
        </>
      )}
    </BasicLayout>
  );
}
