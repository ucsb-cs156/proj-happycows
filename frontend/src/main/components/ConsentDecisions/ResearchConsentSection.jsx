import { Table } from "react-bootstrap";
import { Link } from "react-router";
import {
  gameLabel,
  newestDecisionPerGame,
  useMyConsentDecisions,
} from "main/utils/consentDecisions";

// The games that asked the player whether their data may be used for
// research, with their current decision about each (see issue #445). It
// includes games that are hidden or deleted, or that the player has left.
// A player who was never asked sees nothing here.
export default function ResearchConsentSection() {
  const { data: decisions } = useMyConsentDecisions();

  if (!decisions?.length) {
    return null;
  }

  return (
    <section className="mt-5" data-testid="ResearchConsentSection">
      <h3>Research consent</h3>
      <p>
        These games asked whether the data from your play may be used for
        research. Click a game to read the briefing that you answered, to print
        it, or to change your decision.
      </p>
      <Table striped bordered responsive>
        <thead>
          <tr>
            <th>Game</th>
            <th>Your decision</th>
            <th>Date</th>
          </tr>
        </thead>
        <tbody>
          {newestDecisionPerGame(decisions).map((decision) => (
            <tr key={decision.gameId}>
              <td>
                <Link to={`/profile/consent/${decision.gameId}`}>
                  {gameLabel(decision)}
                </Link>
              </td>
              <td>{decision.agreed ? "Yes" : "No"}</td>
              <td>{new Date(decision.decidedAt).toLocaleDateString()}</td>
            </tr>
          ))}
        </tbody>
      </Table>
    </section>
  );
}
