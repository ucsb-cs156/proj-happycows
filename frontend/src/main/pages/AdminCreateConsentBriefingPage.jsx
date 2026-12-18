import { useState } from "react";
import { Navigate } from "react-router";
import { toast } from "react-toastify";
import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import ConsentBriefingForm from "main/components/ConsentBriefings/ConsentBriefingForm";
import ConsentBriefingView from "main/components/ConsentBriefings/ConsentBriefingView";
import { consentBriefingSections } from "main/components/ConsentBriefings/consentBriefingFields";
import { useBackendMutation } from "main/utils/useBackend";

const emptyContents = {
  title: "",
  ...Object.fromEntries(
    consentBriefingSections.map(({ key }) => [
      key,
      { text: "", notApplicable: false },
    ]),
  ),
};

export default function AdminCreateConsentBriefingPage() {
  const [draftContents, setDraftContents] = useState(emptyContents);
  const mutation = useBackendMutation(
    (content) => ({
      method: "POST",
      url: "/api/consent-briefings",
      data: content,
    }),
    {
      onSuccess: () => toast("Consent briefing created in beta test mode."),
    },
    ["/api/consent-briefings"],
  );

  if (mutation.isSuccess) {
    return <Navigate to="/admin/consent-briefings" />;
  }

  return (
    <BasicLayout>
      <h1>Create Consent Briefing</h1>
      <div className="row g-4">
        <div className="col-lg-6">
          <ConsentBriefingForm
            initialContents={emptyContents}
            onSubmit={(content) => mutation.mutate(content)}
            onChange={setDraftContents}
            submitText="Create Consent Briefing"
            disabled={mutation.isLoading}
          />
        </div>
        <div className="col-lg-6">
          <h2>Live preview</h2>
          <ConsentBriefingView
            briefing={{ content: draftContents, betaTestMode: true }}
          />
        </div>
      </div>
    </BasicLayout>
  );
}
