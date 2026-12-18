import { Button } from "react-bootstrap";
import { useParams } from "react-router";
import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import ConsentBriefingView from "main/components/ConsentBriefings/ConsentBriefingView";
import { useBackend } from "main/utils/useBackend";

export default function GameConsentBriefingPage() {
  const { gameId } = useParams();
  const { data: briefing } = useBackend(
    [`/api/game/consent-briefing?gameId=${gameId}`],
    {
      method: "GET",
      url: "/api/game/consent-briefing",
      params: { gameId },
    },
  );

  return (
    <BasicLayout>
      <Button variant="link" href="/">
        Back to games
      </Button>
      <h1>Consent briefing</h1>
      <ConsentBriefingView briefing={briefing} />
    </BasicLayout>
  );
}
