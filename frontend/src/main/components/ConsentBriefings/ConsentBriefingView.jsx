import { Card } from "react-bootstrap";
import { getConsentBriefingSections } from "./consentBriefingFields";

function ConsentBriefingView({ briefing }) {
  if (!briefing) {
    return <p>Consent briefing unavailable.</p>;
  }

  const content = briefing.content ?? {};
  const consentBriefingSections = getConsentBriefingSections();

  return (
    <Card data-testid="ConsentBriefingView">
      <Card.Body>
        {briefing.betaTestMode && (
          <div
            className="alert alert-warning"
            role="status"
            data-testid="ConsentBriefingView-beta-notice"
          >
            Beta test mode: this briefing is for testing the software only. It
            is not legally binding and will not be used as a basis for actual
            research.
          </div>
        )}
        {!briefing.betaTestMode && briefing.protocolReference && (
          <p data-testid="ConsentBriefingView-protocol-reference">
            Approved protocol or exemption reference:{" "}
            {briefing.protocolReference}
          </p>
        )}
        <Card.Title as="h2">{content.title}</Card.Title>
        {consentBriefingSections.map(({ key, label }, index) => {
          const element = content[key];
          return (
            <section className="mb-3" key={key}>
              <h3 className="h5">{`46.116(b)(${index + 1}): ${label}`}</h3>
              {element?.notApplicable ? (
                <p>Not applicable.</p>
              ) : (
                <p style={{ whiteSpace: "pre-wrap" }}>
                  {element?.text || "No information provided."}
                </p>
              )}
            </section>
          );
        })}
      </Card.Body>
    </Card>
  );
}

export default ConsentBriefingView;
