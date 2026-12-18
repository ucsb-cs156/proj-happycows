import { useState } from "react";
import ConsentBriefingForm from "main/components/ConsentBriefings/ConsentBriefingForm";
import ConsentBriefingView from "main/components/ConsentBriefings/ConsentBriefingView";

const initialContents = {
  title: "HappyCows research study",
  element1: {
    text: "If you consent, we will study how students play HappyCows.",
    notApplicable: false,
  },
  element2: { text: "", notApplicable: false },
  element3: { text: "", notApplicable: false },
  element4: { text: "", notApplicable: true },
  element5: { text: "", notApplicable: false },
  element6: { text: "", notApplicable: true },
  element7: { text: "", notApplicable: false },
  element8: { text: "", notApplicable: false },
  element9: { text: "", notApplicable: false },
};

function ConsentBriefingLivePreview() {
  const [previewContent, setPreviewContent] = useState(initialContents);

  return (
    <div className="row g-4">
      <div className="col-lg-6">
        <h2>Author briefing</h2>
        <ConsentBriefingForm
          initialContents={initialContents}
          onChange={setPreviewContent}
          submitText="Save draft"
        />
      </div>
      <div className="col-lg-6">
        <h2>Player preview</h2>
        <ConsentBriefingView
          briefing={{
            id: 1,
            content: previewContent,
            betaTestMode: true,
            locked: false,
            protocolReference: null,
          }}
        />
      </div>
    </div>
  );
}

export default {
  title: "components/ConsentBriefings/LivePreview",
  component: ConsentBriefingLivePreview,
};

export const EditablePreview = {};
