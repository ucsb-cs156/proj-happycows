import { useState } from "react";
import { Button } from "react-bootstrap";
import { Navigate, useParams } from "react-router";
import { toast } from "react-toastify";
import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import ConsentBriefingForm from "main/components/ConsentBriefings/ConsentBriefingForm";
import ConsentBriefingView from "main/components/ConsentBriefings/ConsentBriefingView";
import { useBackend, useBackendMutation } from "main/utils/useBackend";

export default function AdminEditConsentBriefingPage() {
  const { id } = useParams();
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
    return <Navigate to={`/admin/consent-briefings/${id}`} />;
  }

  if (briefing?.locked) {
    return (
      <BasicLayout>
        <h1>Consent Briefing Locked</h1>
        <p className="alert alert-info" role="note">
          This briefing is locked because it is attached to a game. It cannot be
          edited or deleted; preserving its content keeps the consent version
          associated with that game unchanged.
        </p>
        <Button href={`/admin/consent-briefings/${id}`}>View briefing</Button>
      </BasicLayout>
    );
  }

  return (
    <BasicLayout>
      <h1>Edit Consent Briefing</h1>
      {briefing && (
        <div className="row g-4">
          <div className="col-lg-6">
            <ConsentBriefingForm
              initialContents={briefing.content}
              onSubmit={(content) => mutation.mutate(content)}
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
