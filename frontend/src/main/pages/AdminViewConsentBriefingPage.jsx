import { useRef } from "react";
import { Button, ButtonGroup } from "react-bootstrap";
import { useNavigate, useParams, Link } from "react-router";
import { toast } from "react-toastify";
import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import BriefingApproval from "main/components/ConsentBriefings/BriefingApproval";
import BriefingOwner from "main/components/ConsentBriefings/BriefingOwner";
import ConsentBriefingView from "main/components/ConsentBriefings/ConsentBriefingView";
import DownloadBriefing from "main/components/ConsentBriefings/DownloadBriefing";
import { useBackend, useBackendMutation } from "main/utils/useBackend";
import { formatDateTime } from "main/utils/dateUtils";
import { useAdminView, useViewPath } from "main/utils/instructorView";
import { WHY_LOCKED, useDescribeGame } from "main/utils/consentBriefings";

export default function AdminViewConsentBriefingPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const duplicating = useRef(false);
  const { data: briefing } = useBackend([`/api/consent-briefings/${id}`], {
    // Stryker disable next-line StringLiteral: Axios defaults an empty method to GET.
    method: "GET",
    url: `/api/consent-briefings/${id}`,
  });
  const describeGame = useDescribeGame();
  // the owner and the approval are only for admins, and not in the instructor
  // view (#500)
  const isAdmin = useAdminView();
  const viewPath = useViewPath();
  const duplicateMutation = useBackendMutation(
    () => ({
      method: "POST",
      url: `/api/consent-briefings/${id}/clone`,
    }),
    {
      onSuccess: (copy) => {
        toast("Consent briefing duplicated. This is the copy.");
        navigate(viewPath(`/admin/consent-briefings/${copy.id}`));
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
        <Button
          variant="secondary"
          as={Link}
          to={viewPath("/admin/consent-briefings")}
        >
          All Consent Briefings
        </Button>
        {briefing && !briefing.locked && (
          <Button
            variant="primary"
            as={Link}
            to={viewPath(`/admin/consent-briefings/${briefing.id}/edit`)}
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
        {briefing && (
          <DownloadBriefing
            url={`/api/consent-briefings/${briefing.id}/file`}
          />
        )}
      </ButtonGroup>
      {briefing && (
        <>
          <h1>{briefing.content?.title || "Consent Briefing"}</h1>
          {briefing.locked && (
            <p className="alert alert-info" role="note">
              {WHY_LOCKED}
            </p>
          )}
          <p>
            ID: {briefing.id}
            {briefing.clonedFromId != null &&
              ` (duplicated from ${briefing.clonedFromId})`}{" "}
            ·{" "}
            {isAdmin && (
              <>
                Owner: <BriefingOwner briefing={briefing} /> ·{" "}
              </>
            )}
            Created: {formatDateTime(briefing.createdAt)} · Game:{" "}
            {describeGame(briefing)}
          </p>
          <BriefingApproval briefing={briefing} isAdmin={isAdmin} />
          <ConsentBriefingView briefing={briefing} />
        </>
      )}
    </BasicLayout>
  );
}
