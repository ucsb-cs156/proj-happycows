import { Badge, Button, Card } from "react-bootstrap";
import { formatDateTime } from "main/utils/dateUtils";
import { describeStatus } from "main/utils/consentBriefings";
import { useViewPath } from "main/utils/instructorView";
import { Link } from "react-router";

const count = (names, verb) =>
  names.length === 1
    ? `1 player has${verb}`
    : `${names.length} players have${verb}`;

function Names({ summary, names }) {
  if (names.length === 0) {
    return <p className="mb-2">{summary}</p>;
  }
  return (
    <details className="mb-2">
      <summary>{summary}</summary>
      <ul>
        {names.map((name, index) => (
          <li key={index}>{name}</li>
        ))}
      </ul>
    </details>
  );
}

/**
 * One of the briefings of a game, for the people who manage it: whether it is
 * active, and who has decided about it (see issue #506). It must not show what
 * anybody decided.
 *
 * - briefing: from GET /api/game/consent-briefings
 * - notDecided: the names of the players who have not decided about the active one
 * - onDetach: called to take the briefing off the game
 */
export default function BriefingOfGame({
  briefing,
  notDecided,
  onDetach,
  disabled,
}) {
  const { id, title, attachedAt, active, detachable, decided } = briefing;
  const viewPath = useViewPath();

  return (
    <Card className="mb-3" data-testid={`BriefingOfGame-${id}`}>
      <Card.Body>
        <Card.Title as="h2" className="h5">
          <Link to={viewPath(`/admin/consent-briefings/${id}`)}>{title}</Link>{" "}
          <Badge bg={active ? "success" : "secondary"}>
            {active ? "Active" : "Not active"}
          </Badge>
        </Card.Title>
        <p className="mb-2">
          ID: {id} · {describeStatus(briefing)} · Attached:{" "}
          {formatDateTime(attachedAt)}
        </p>
        <Names summary={count(decided, " decided about it")} names={decided} />
        {active && (
          <Names
            summary={count(notDecided, "n't decided about it yet")}
            names={notDecided}
          />
        )}
        {detachable ? (
          <Button
            size="sm"
            variant="outline-danger"
            disabled={disabled}
            onClick={onDetach}
          >
            Detach
          </Button>
        ) : (
          <p className="mb-0 text-muted">
            It stays with this game, because players have already decided about
            it.
          </p>
        )}
      </Card.Body>
    </Card>
  );
}
