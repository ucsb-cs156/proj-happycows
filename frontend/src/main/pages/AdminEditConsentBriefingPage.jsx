import { useState } from "react";
import { Button } from "react-bootstrap";
import { Navigate, useParams, Link } from "react-router";
import { toast } from "react-toastify";
import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import ConsentBriefingForm from "main/components/ConsentBriefings/ConsentBriefingForm";
import ConsentBriefingView from "main/components/ConsentBriefings/ConsentBriefingView";
import { useBackend, useBackendMutation } from "main/utils/useBackend";
import { WHY_LOCKED } from "main/utils/consentBriefings";
import { useViewPath } from "main/utils/instructorView";

const TAKES_APPROVAL_AWAY =
  "If you save changes, this briefing is no longer approved. An admin can approve it again once the Human Subjects Committee has approved the new text.";

export default function AdminEditConsentBriefingPage() {
  const { id } = useParams();
  const viewPath = useViewPath();
  const [draftContents, setDraftContents] = useState(null);
  const { data: briefing } = useBackend([`/api/consent-briefings/${id}`], {
    // Stryker disable next-line StringLiteral: Axios defaults an empty method to GET.
    method: "GET",
    url: `/api/consent-briefings/${id}`,
  });
  const mutation = useBackendMutation(
    (content) => ({
      method: "PUT",
      url: `/api/consent-briefings/${id}`,
      data: content,
    }),
    {
      onSuccess: () =>
        toast("Consent briefing updated. It is now in beta test mode."),
    },
    ["/api/consent-briefings", `/api/consent-briefings/${id}`],
  );

  if (mutation.isSuccess) {
    return <Navigate to={viewPath(`/admin/consent-briefings/${id}`)} />;
  }

  if (briefing?.locked) {
    return (
      <BasicLayout>
        <h1>Consent Briefing in Use</h1>
        <p className="alert alert-info" role="note">
          {WHY_LOCKED}
        </p>
        <Button as={Link} to={viewPath(`/admin/consent-briefings/${id}`)}>
          View briefing
        </Button>
      </BasicLayout>
    );
  }

  const save = (content) => {
    if (
      briefing.betaTestMode ||
      window.confirm(`${TAKES_APPROVAL_AWAY} Continue?`)
    ) {
      mutation.mutate(content);
    }
  };

  return (
    <BasicLayout>
      <h1>Edit Consent Briefing</h1>
      {briefing?.betaTestMode === false && (
        <p className="alert alert-warning" role="alert">
          {TAKES_APPROVAL_AWAY} To keep the approved text, duplicate the
          briefing, and edit the copy.
        </p>
      )}
      {briefing && (
        <div className="row g-4">
          <div className="col-lg-6">
            <ConsentBriefingForm
              initialContents={briefing.content}
              onSubmit={save}
              onChange={setDraftContents}
              submitText="Save Changes"
              disabled={mutation.isLoading}
            />
          </div>
          <div className="col-lg-6">
            <h2>Live preview</h2>
            <ConsentBriefingView
              briefing={{
                ...briefing,
                content: draftContents ?? briefing.content,
                betaTestMode: true,
                protocolReference: null,
              }}
            />
          </div>
        </div>
      )}
    </BasicLayout>
  );
}
